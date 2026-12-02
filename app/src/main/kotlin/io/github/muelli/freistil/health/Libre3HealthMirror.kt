// SPDX-License-Identifier: AGPL-3.0-or-later
// Writes usable stored readings to Health Connect. Runs after the store has saved them (D57).
package io.github.muelli.freistil.health

import android.content.Context
import io.github.muelli.freistil.protocol.Libre3DataWatcher
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalPage
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.store.Libre3StoreFactory
import io.github.muelli.freistil.store.readings.Libre3ReadingsMirrorSource
import java.time.ZoneId
import java.util.concurrent.Executor
import java.util.concurrent.Executors

class Libre3HealthMirror(
    private val source: Libre3ReadingsMirrorSource,
    private val client: Libre3HealthClient,
    private val settings: Libre3HealthSettings,
    private val zone: ZoneId,
    private val executor: Executor,
) : Libre3DataWatcher {

    // The driver calls these on its BLE thread. They only post a job.
    override fun onRealtime(identity: Libre3SensorIdentity, reading: Libre3GlucoseReading) {
        post(identity.serialNumber, listOf(reading.lifeCount))
    }

    override fun onClinical(identity: Libre3SensorIdentity, record: Libre3ClinicalRecord) {
        post(identity.serialNumber, listOf(record.lifeCount))
    }

    override fun onHistoricalPage(identity: Libre3SensorIdentity, page: Libre3HistoricalPage) {
        post(identity.serialNumber, page.samples.map { it.lifeCount })
    }

    // Runs a due full sync on the executor.
    fun start() {
        executor.execute { if (settings.needsFullSync) syncAll() }
    }

    private fun post(serial: String, lifeCounts: List<Int>) {
        executor.execute { mirror(serial, lifeCounts) }
    }

    private fun mirror(serial: String, lifeCounts: List<Int>) {
        if (!settings.enabled) return
        try {
            if (!client.canWrite()) {
                settings.needsFullSync = true
                return
            }
            val records = mutableListOf<Libre3HealthRecord>()
            val dropped = mutableListOf<String>()
            for (row in lifeCounts.mapNotNull { source.find(serial, it) }) {
                val record = Libre3HealthRecordMapper.map(row, zone)
                if (record != null) {
                    records += record
                } else {
                    dropped += Libre3HealthRecordMapper.clientRecordId(row.serial, row.lifeCount)
                }
            }
            if (records.isNotEmpty()) client.upsert(records)
            if (dropped.isNotEmpty()) client.delete(dropped)
        } catch (e: Exception) {
            settings.needsFullSync = true
            Libre3Log.w("health mirror: write failed, full sync due (${e.javaClass.simpleName})")
        }
    }

    private fun syncAll() {
        try {
            if (!settings.enabled || !client.canWrite()) return
            val records = source.allUsable().mapNotNull { Libre3HealthRecordMapper.map(it, zone) }
            // Batches keep each Health Connect call small.
            records.chunked(BATCH_SIZE).forEach { client.upsert(it) }
            settings.needsFullSync = false
            Libre3Log.i("health mirror: full sync done, ${records.size} records")
        } catch (e: Exception) {
            // The mark stays set. The next start tries again.
            Libre3Log.w("health mirror: full sync failed (${e.javaClass.simpleName})")
        }
    }

    companion object {
        const val BATCH_SIZE = 1000

        @Volatile
        private var instance: Libre3HealthMirror? = null

        // One mirror per process.
        fun forApp(context: Context): Libre3HealthMirror =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(app: Context): Libre3HealthMirror = Libre3HealthMirror(
            source = Libre3StoreFactory.mirrorSource(app),
            client = Libre3HealthConnectClient(app),
            settings = Libre3HealthPrefs(app),
            zone = ZoneId.systemDefault(),
            executor = Executors.newSingleThreadExecutor(),
        )
    }
}
