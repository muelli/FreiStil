// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10d1, rule 3). Read-only for the implementing worker.
// The store side of the driver: every record goes to the readings repository, and the backfill
// state (newest stored minute, cursor of D44) comes from the database and the prefs.
package io.github.muelli.freistil.store.readings

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.backfill.Libre3BackfillCursor
import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalPage
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.identity.Libre3SensorPrefs
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.parse.Libre3SensorCondition
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class Libre3StoreAdaptersTest {

    private companion object {
        const val SERIAL = "3RRC989AQQ"
        const val ACTIVATED = 1_700_000_000_000L
    }

    private class MemoryPrefs : Libre3SensorPrefs {
        val values = HashMap<String, Any?>()
        override fun getString(key: String) = values[key] as String?
        override fun getInt(key: String, defaultValue: Int) = values[key] as Int? ?: defaultValue
        override fun getLong(key: String, defaultValue: Long) = values[key] as Long? ?: defaultValue
        override fun getBoolean(key: String, defaultValue: Boolean) = values[key] as Boolean? ?: defaultValue
        override fun editAndWait(block: Libre3SensorPrefs.Editor.() -> Unit): Boolean {
            edit(block)
            return true
        }
        override fun edit(block: Libre3SensorPrefs.Editor.() -> Unit) {
            object : Libre3SensorPrefs.Editor {
                override fun putString(key: String, value: String?) { values[key] = value }
                override fun putInt(key: String, value: Int) { values[key] = value }
                override fun putLong(key: String, value: Long) { values[key] = value }
                override fun putBoolean(key: String, value: Boolean) { values[key] = value }
                override fun remove(key: String) { values.remove(key) }
                override fun clear() = values.clear()
            }.block()
        }
    }

    private lateinit var db: Libre3ReadingsDatabase
    private lateinit var watcher: Libre3ReadingsDataWatcher
    private val prefs = MemoryPrefs()
    private lateinit var state: Libre3StoreBackfillState

    private val identity = Libre3SensorIdentity(
        serialNumber = SERIAL, bleAddress = "AA:BB:CC:DD:EE:FF", blePin = byteArrayOf(1, 2, 3, 4), receiverId = 7,
        generation = 1, warmupMinutes = 60, wearDurationMinutes = 20160, activatedAtMs = ACTIVATED,
    )

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        watcher = Libre3ReadingsDataWatcher(Libre3ReadingRepository(db.readings()))
        state = Libre3StoreBackfillState(db.readings(), prefs)
    }

    @After
    fun close() = db.close()

    private fun realtime(lifeCount: Int, mgdl: Int = 120) = Libre3GlucoseReading(
        lifeCount = lifeCount,
        glucoseMgdl = mgdl,
        uncappedGlucoseMgdl = mgdl,
        rateOfChangeMgdlPerMinute = 0.5,
        trend = Libre3Trend.STABLE,
        sensorCondition = Libre3SensorCondition.OK,
        dataQualityGood = true,
        actionable = true,
        trendAndStatusByte = 0x0B,
    )

    @Test
    fun aRealtimeReadingIsStoredForTheSensorOfTheIdentity() {
        watcher.onRealtime(identity, realtime(100))
        val row = db.readings().find(SERIAL, 100)!!
        assertThat(row.source).isEqualTo(Libre3ReadingSource.REALTIME)
        assertThat(row.timestampMs).isEqualTo(ACTIVATED + 100 * 60_000L)
        assertThat(row.usable).isTrue()
    }

    @Test
    fun aReadingDuringWarmUpIsStoredButNotUsable() {
        watcher.onRealtime(identity, realtime(30))
        assertThat(db.readings().find(SERIAL, 30)!!.usable).isFalse()
    }

    @Test
    fun aClinicalRecordIsStored() {
        watcher.onClinical(identity, Libre3ClinicalRecord(200, 0, 0, 0, 0, 140, 120))
        val row = db.readings().find(SERIAL, 200)!!
        assertThat(row.source).isEqualTo(Libre3ReadingSource.CLINICAL)
        assertThat(row.glucoseMgdl).isEqualTo(140)
    }

    @Test
    fun everySampleOfAHistoricalPageIsStored() {
        // Page plaintext from the ported Libre3BackfillTest in :protocol.
        val plain = "8e0369006b006d006b0069006e00".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val page = Libre3HistoricalPage.parse(plain)
        watcher.onHistoricalPage(identity, page)
        assertThat(db.readings().count()).isEqualTo(page.samples.size)
        page.samples.forEach { sample ->
            val row = db.readings().find(SERIAL, sample.lifeCount)!!
            assertThat(row.source).isEqualTo(Libre3ReadingSource.HISTORICAL)
            assertThat(row.rawValue).isEqualTo(sample.rawValue)
        }
    }

    @Test
    fun aSensorWithoutActivationTimeStoresNothing() {
        watcher.onRealtime(identity.copy(activatedAtMs = 0L), realtime(100))
        assertThat(db.readings().count()).isEqualTo(0)
    }

    @Test
    fun theNewestStoredMinuteIsPerSensor() {
        assertThat(state.newestStoredLifeCount(SERIAL)).isNull()
        watcher.onRealtime(identity, realtime(100))
        watcher.onRealtime(identity, realtime(105))
        watcher.onRealtime(identity.copy(serialNumber = "OTHER00001"), realtime(900))
        assertThat(state.newestStoredLifeCount(SERIAL)).isEqualTo(105)
        assertThat(state.newestStoredLifeCount("OTHER00001")).isEqualTo(900)
    }

    @Test
    fun theDaoAnswersTheNewestMinuteOfOneSensor() {
        assertThat(db.readings().newestLifeCount(SERIAL)).isNull()
        watcher.onClinical(identity, Libre3ClinicalRecord(300, 0, 0, 0, 0, 140, 120))
        assertThat(db.readings().newestLifeCount(SERIAL)).isEqualTo(300)
    }

    @Test
    fun noCursorIsStoredAtFirst() {
        assertThat(state.loadCursor(SERIAL)).isNull()
    }

    @Test
    fun aSavedCursorIsLoadedAgain() {
        state.saveCursor(SERIAL, Libre3BackfillCursor(990, 20))
        assertThat(state.loadCursor(SERIAL)).isEqualTo(Libre3BackfillCursor(990, 20))
        assertThat(Libre3StoreBackfillState(db.readings(), prefs).loadCursor(SERIAL)).isEqualTo(Libre3BackfillCursor(990, 20))
    }

    @Test
    fun theCursorOfAnotherSensorIsNotUsed() {
        state.saveCursor("OTHER00001", Libre3BackfillCursor(500, 40))
        assertThat(state.loadCursor(SERIAL)).isNull()
    }

    @Test
    fun aNewSensorReplacesTheCursorOfTheOldOne() {
        state.saveCursor("OTHER00001", Libre3BackfillCursor(500, 40))
        state.saveCursor(SERIAL, Libre3BackfillCursor(10, 10))
        assertThat(state.loadCursor(SERIAL)).isEqualTo(Libre3BackfillCursor(10, 10))
        assertThat(state.loadCursor("OTHER00001")).isNull()
    }

    @Test
    fun theSerialIsNotPartOfAnyPrefsKey() {
        state.saveCursor(SERIAL, Libre3BackfillCursor(990, 20))
        assertThat(prefs.values.keys.none { it.contains(SERIAL) }).isTrue()
    }
}
