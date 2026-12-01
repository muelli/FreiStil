// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP11c, rule 3). Read-only for the implementing worker.
// One row per sensor serial and minute counter (lifeCount). For the same minute a realtime reading
// beats a clinical record, and a clinical record beats a historical sample.
package io.github.muelli.freistil.store.readings

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalSample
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
class Libre3ReadingRepositoryTest {

    private companion object {
        const val SERIAL = "3RRC989AQQ"
        const val ACTIVATED = 1_700_000_000_000L
        const val WEAR = 20160
        const val WARMUP = 60
    }

    private lateinit var db: Libre3ReadingsDatabase
    private lateinit var repo: Libre3ReadingRepository

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = Libre3ReadingRepository(db.readings())
    }

    @After
    fun close() = db.close()

    private fun realtime(lifeCount: Int, mgdl: Int = 120, good: Boolean = true) = Libre3GlucoseReading(
        lifeCount = lifeCount,
        glucoseMgdl = mgdl,
        uncappedGlucoseMgdl = mgdl,
        rateOfChangeMgdlPerMinute = 0.5,
        trend = Libre3Trend.STABLE,
        sensorCondition = Libre3SensorCondition.OK,
        dataQualityGood = good,
        actionable = true,
        trendAndStatusByte = 0x0B,
    )

    private fun clinical(lifeCount: Int, raw: Int = 110) = Libre3ClinicalRecord(lifeCount, 0, 0, 0, 0, raw, raw)

    private fun addRealtime(lifeCount: Int, mgdl: Int = 120, good: Boolean = true, serial: String = SERIAL) =
        repo.addRealtime(serial, ACTIVATED, WEAR, WARMUP, realtime(lifeCount, mgdl, good))

    private fun addClinical(lifeCount: Int, raw: Int = 110) = repo.addClinical(SERIAL, ACTIVATED, WEAR, WARMUP, clinical(lifeCount, raw))

    private fun addHistorical(lifeCount: Int, raw: Int = 100) =
        repo.addHistorical(SERIAL, ACTIVATED, WEAR, WARMUP, Libre3HistoricalSample(lifeCount, raw))

    @Test
    fun aRealtimeReadingIsStoredWithItsSensorTime() {
        assertThat(addRealtime(100)).isTrue()
        val row = db.readings().find(SERIAL, 100)!!
        assertThat(row.timestampMs).isEqualTo(ACTIVATED + 100 * 60_000L)
        assertThat(row.glucoseMgdl).isEqualTo(120)
        assertThat(row.source).isEqualTo(Libre3ReadingSource.REALTIME)
        assertThat(row.trend).isEqualTo("Flat")
        assertThat(row.usable).isTrue()
    }

    @Test
    fun theSameMinuteIsStoredOnce() {
        addRealtime(100)
        addRealtime(100)
        assertThat(db.readings().count()).isEqualTo(1)
    }

    @Test
    fun realtimeReplacesAClinicalRecordOfTheSameMinute() {
        addClinical(100, raw = 111)
        addRealtime(100, mgdl = 120)
        val row = db.readings().find(SERIAL, 100)!!
        assertThat(row.source).isEqualTo(Libre3ReadingSource.REALTIME)
        assertThat(row.glucoseMgdl).isEqualTo(120)
    }

    @Test
    fun aClinicalRecordDoesNotReplaceRealtime() {
        addRealtime(100, mgdl = 120)
        assertThat(addClinical(100, raw = 111)).isFalse()
        assertThat(db.readings().find(SERIAL, 100)!!.source).isEqualTo(Libre3ReadingSource.REALTIME)
    }

    @Test
    fun clinicalBeatsHistoricalInBothOrders() {
        addHistorical(200)
        addClinical(200)
        assertThat(db.readings().find(SERIAL, 200)!!.source).isEqualTo(Libre3ReadingSource.CLINICAL)
        addClinical(205)
        assertThat(addHistorical(205)).isFalse()
        assertThat(db.readings().find(SERIAL, 205)!!.source).isEqualTo(Libre3ReadingSource.CLINICAL)
    }

    @Test
    fun aClinicalReplayFillsAGapBeforeRealtime() {
        addRealtime(100)
        for (minute in 95..99) addClinical(minute)
        assertThat(db.readings().between(ACTIVATED, ACTIVATED + 200 * 60_000L).map { it.lifeCount })
            .containsExactly(95, 96, 97, 98, 99, 100).inOrder()
    }

    @Test
    fun twoSensorsKeepTheirOwnMinutes() {
        addRealtime(100, serial = "A000000001")
        addRealtime(100, serial = "B000000002")
        assertThat(db.readings().count()).isEqualTo(2)
    }

    @Test
    fun withoutAnActivationTimeNothingIsStored() {
        assertThat(repo.addRealtime(SERIAL, 0L, WEAR, WARMUP, realtime(100))).isFalse()
        assertThat(repo.addClinical(SERIAL, 0L, WEAR, WARMUP, clinical(100))).isFalse()
        assertThat(db.readings().count()).isEqualTo(0)
    }

    @Test
    fun readingsDuringWarmupAreStoredButNotUsable() {
        addRealtime(10)
        addClinical(11)
        assertThat(db.readings().find(SERIAL, 10)!!.usable).isFalse()
        assertThat(db.readings().find(SERIAL, 11)!!.usable).isFalse()
    }

    @Test
    fun aReadingOfBadQualityIsStoredButNotUsable() {
        addRealtime(100, good = false)
        assertThat(db.readings().find(SERIAL, 100)!!.usable).isFalse()
    }

    @Test
    fun aRawValueWithoutAnMgdlIsStoredWithoutOne() {
        addClinical(100, raw = 0)
        val row = db.readings().find(SERIAL, 100)!!
        assertThat(row.glucoseMgdl).isNull()
        assertThat(row.rawValue).isEqualTo(0)
        assertThat(row.usable).isFalse()
    }

    @Test
    fun betweenReturnsOnlyTheRangeInTimeOrder() {
        addRealtime(300)
        addRealtime(100)
        addRealtime(200)
        val rows = db.readings().between(ACTIVATED + 150 * 60_000L, ACTIVATED + 300 * 60_000L)
        assertThat(rows.map { it.lifeCount }).containsExactly(200, 300).inOrder()
    }

    @Test
    fun allReturnsEveryRowInTimeOrder() {
        addRealtime(300)
        addClinical(100)
        addHistorical(200)
        assertThat(db.readings().all().map { it.lifeCount }).containsExactly(100, 200, 300).inOrder()
    }
}
