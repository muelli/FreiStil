// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19a, rule 3). Read-only for the implementing worker.
// D57: the mirror runs after the store. For each sensor message it reads back the rows the store
// kept and writes the usable ones; a kept row that is not usable is deleted from Health Connect.
// Nothing happens while the mirror is off. Without the permission, or on any failure, a full sync
// is marked due; start() then writes every usable row in batches of 1000. No error escapes.
package io.github.muelli.freistil.health

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalPage
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.parse.Libre3SensorCondition
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.store.readings.Libre3ReadingsMirrorSource
import io.github.muelli.freistil.store.readings.Libre3StoredReading
import java.time.ZoneOffset
import java.util.concurrent.Executor
import org.junit.Test

class Libre3HealthMirrorTest {

    private companion object {
        const val SERIAL = "3RRC989AQQ"
        const val T0 = 1_800_000_000_000L
    }

    private class FakeSource : Libre3ReadingsMirrorSource {
        val rows = linkedMapOf<Pair<String, Int>, Libre3StoredReading>()
        var fail = false
        override fun find(serial: String, lifeCount: Int): Libre3StoredReading? {
            if (fail) error("store broke")
            return rows[serial to lifeCount]
        }
        override fun allUsable(): List<Libre3StoredReading> {
            if (fail) error("store broke")
            return rows.values.filter { it.usable && it.glucoseMgdl != null }.sortedBy { it.timestampMs }
        }
    }

    private class FakeClient : Libre3HealthClient {
        var writable = true
        var failUpsertAt = -1
        val upserts = mutableListOf<List<Libre3HealthRecord>>()
        val deletes = mutableListOf<List<String>>()
        override fun canWrite() = writable
        override fun upsert(records: List<Libre3HealthRecord>) {
            if (upserts.size == failUpsertAt) error("quota")
            upserts += records
        }
        override fun delete(clientRecordIds: List<String>) {
            deletes += clientRecordIds
        }
    }

    private class FakeSettings(
        override var enabled: Boolean = true,
        override var needsFullSync: Boolean = false,
        override var showOthers: Boolean = false,
    ) : Libre3HealthSettings

    private val source = FakeSource()
    private val client = FakeClient()
    private val settings = FakeSettings()
    private val mirror = Libre3HealthMirror(source, client, settings, ZoneOffset.UTC, Executor { it.run() })

    private val identity = Libre3SensorIdentity(SERIAL, "AA:BB:CC:DD:EE:FF", ByteArray(4), 42, 0, 60, 20160, T0)

    private fun put(lifeCount: Int, source: String = "REALTIME", mgdl: Int? = 120, usable: Boolean = true) {
        this.source.rows[SERIAL to lifeCount] =
            Libre3StoredReading(SERIAL, lifeCount, T0 + lifeCount * 60_000L, mgdl, 1200, source, null, null, usable)
    }

    private fun record(lifeCount: Int, version: Long = 3L, mgdl: Double = 120.0) =
        Libre3HealthRecord("freistil-$SERIAL-$lifeCount", version, T0 + lifeCount * 60_000L, 0, mgdl)

    private fun realtime(lifeCount: Int) = Libre3GlucoseReading(
        lifeCount = lifeCount,
        glucoseMgdl = 120,
        uncappedGlucoseMgdl = 120,
        rateOfChangeMgdlPerMinute = 0.5,
        trend = Libre3Trend.STABLE,
        sensorCondition = Libre3SensorCondition.OK,
        dataQualityGood = true,
        actionable = true,
        trendAndStatusByte = 0x0B,
    )

    @Test
    fun aRealtimeReadingWritesTheRowTheStoreKept() {
        put(100, mgdl = 131)
        mirror.onRealtime(identity, realtime(100))
        assertThat(client.upserts).containsExactly(listOf(record(100, mgdl = 131.0)))
        assertThat(client.deletes).isEmpty()
    }

    @Test
    fun theStoredRowWinsOverTheMessage() {
        // The store kept a clinical row for this minute; the mirror writes that one.
        put(200, source = "CLINICAL", mgdl = 140)
        mirror.onClinical(identity, Libre3ClinicalRecord(200, 0, 0, 0, 0, 140, 120))
        assertThat(client.upserts).containsExactly(listOf(record(200, version = 2L, mgdl = 140.0)))
    }

    @Test
    fun aHistoricalPageIsWrittenInOneCallAndUnusableRowsAreDeleted() {
        put(300, source = "HISTORICAL")
        put(305, source = "HISTORICAL", usable = false)
        put(310, source = "HISTORICAL")
        mirror.onHistoricalPage(identity, Libre3HistoricalPage(300, listOf(1200, 1200, 1200)))
        assertThat(client.upserts).containsExactly(listOf(record(300, version = 1L), record(310, version = 1L)))
        assertThat(client.deletes).containsExactly(listOf("freistil-$SERIAL-305"))
    }

    @Test
    fun aMessageWithoutAStoredRowWritesNothing() {
        mirror.onRealtime(identity, realtime(400))
        assertThat(client.upserts).isEmpty()
        assertThat(client.deletes).isEmpty()
        assertThat(settings.needsFullSync).isFalse()
    }

    @Test
    fun nothingHappensWhileTheMirrorIsOff() {
        settings.enabled = false
        put(100)
        mirror.onRealtime(identity, realtime(100))
        assertThat(client.upserts).isEmpty()
        assertThat(settings.needsFullSync).isFalse()
    }

    @Test
    fun withoutThePermissionAFullSyncIsMarkedDue() {
        client.writable = false
        put(100)
        mirror.onRealtime(identity, realtime(100))
        assertThat(client.upserts).isEmpty()
        assertThat(settings.needsFullSync).isTrue()
    }

    @Test
    fun aFailedWriteMarksAFullSyncDueAndDoesNotThrow() {
        client.failUpsertAt = 0
        put(100)
        mirror.onRealtime(identity, realtime(100))
        assertThat(settings.needsFullSync).isTrue()
    }

    @Test
    fun aFailingStoreMarksAFullSyncDueAndDoesNotThrow() {
        source.fail = true
        mirror.onRealtime(identity, realtime(100))
        assertThat(settings.needsFullSync).isTrue()
    }

    @Test
    fun startWritesEveryUsableRowInBatchesOfAThousandAndClearsTheMark() {
        (1..2500).forEach { put(it) }
        put(2501, usable = false)
        settings.needsFullSync = true
        mirror.start()
        assertThat(client.upserts.map { it.size }).containsExactly(1000, 1000, 500).inOrder()
        assertThat(client.upserts.first().first()).isEqualTo(record(1))
        assertThat(client.upserts.last().last()).isEqualTo(record(2500))
        assertThat(settings.needsFullSync).isFalse()
    }

    @Test
    fun startDoesNothingWhenNoFullSyncIsDue() {
        put(1)
        mirror.start()
        assertThat(client.upserts).isEmpty()
    }

    @Test
    fun startDoesNothingWhileTheMirrorIsOff() {
        put(1)
        settings.enabled = false
        settings.needsFullSync = true
        mirror.start()
        assertThat(client.upserts).isEmpty()
        assertThat(settings.needsFullSync).isTrue()
    }

    @Test
    fun startWithoutThePermissionKeepsTheMark() {
        put(1)
        settings.needsFullSync = true
        client.writable = false
        mirror.start()
        assertThat(client.upserts).isEmpty()
        assertThat(settings.needsFullSync).isTrue()
    }

    @Test
    fun aFullSyncThatFailsHalfwayKeepsTheMark() {
        (1..2500).forEach { put(it) }
        settings.needsFullSync = true
        client.failUpsertAt = 1
        mirror.start()
        assertThat(client.upserts).hasSize(1)
        assertThat(settings.needsFullSync).isTrue()
    }

    @Test
    fun theBatchSizeIsTheAgreedOne() {
        assertThat(Libre3HealthMirror.BATCH_SIZE).isEqualTo(1000)
    }
}
