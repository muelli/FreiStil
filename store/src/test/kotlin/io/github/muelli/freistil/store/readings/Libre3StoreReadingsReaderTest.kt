// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12a and WP12h, rule 3). Read-only for the implementing worker.
// The screen reads only usable rows with a glucose value; warm-up rows and rows without a value stay hidden.
package io.github.muelli.freistil.store.readings

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.Libre3StoreFactory
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class Libre3StoreReadingsReaderTest {

    private lateinit var db: Libre3ReadingsDatabase
    private lateinit var reader: Libre3ReadingsReader

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        reader = Libre3StoreReadingsReader(db.readings())
    }

    @After
    fun close() = db.close()

    private fun row(
        lifeCount: Int,
        timestampMs: Long,
        mgdl: Int? = 120,
        source: Libre3ReadingSource = Libre3ReadingSource.REALTIME,
        trend: String? = "Flat",
        usable: Boolean = true,
        serial: String = "3RRC989AQQ",
    ) = Libre3ReadingEntity(serial, lifeCount, timestampMs, mgdl, 1000, source, trend, 0.0, usable)

    private fun store(vararg rows: Libre3ReadingEntity) = rows.forEach { db.readings().storeIfHigherRank(it) }

    @Test
    fun anEmptyStoreHasNoNewestReading() {
        assertThat(reader.newest()).isNull()
        assertThat(reader.since(0L)).isEmpty()
    }

    @Test
    fun theNewestReadingIsTheOneWithTheLatestTime() {
        store(row(100, 6_000_000L, mgdl = 110), row(101, 6_060_000L, mgdl = 115), row(99, 5_940_000L, mgdl = 105))
        assertThat(reader.newest()).isEqualTo(Libre3DisplayReading(6_060_000L, 115, "Flat"))
    }

    @Test
    fun aReadingThatIsNotUsableIsNeverShown() {
        store(row(100, 6_000_000L, mgdl = 110), row(101, 6_060_000L, mgdl = 300, usable = false))
        assertThat(reader.newest()!!.glucoseMgdl).isEqualTo(110)
        assertThat(reader.since(0L).map { it.glucoseMgdl }).containsExactly(110)
    }

    @Test
    fun aReadingWithoutAGlucoseValueIsNeverShown() {
        store(row(100, 6_000_000L, mgdl = 110), row(101, 6_060_000L, mgdl = null))
        assertThat(reader.newest()!!.glucoseMgdl).isEqualTo(110)
        assertThat(reader.since(0L)).hasSize(1)
    }

    @Test
    fun sinceGivesTheReadingsFromThatTimeOnOldestFirst() {
        store(row(102, 6_120_000L, mgdl = 130), row(100, 6_000_000L, mgdl = 110), row(101, 6_060_000L, mgdl = 120))
        assertThat(reader.since(6_060_000L).map { it.timestampMs }).containsExactly(6_060_000L, 6_120_000L).inOrder()
    }

    @Test
    fun aHistoryRowHasNoTrend() {
        store(row(100, 6_000_000L, source = Libre3ReadingSource.HISTORICAL, trend = null))
        assertThat(reader.newest()!!.trendArrowName).isNull()
    }

    @Test
    fun readingsOfAnEarlierSensorAreShownToo() {
        store(row(100, 6_000_000L, mgdl = 110, serial = "OLD0000001"), row(5, 9_000_000L, mgdl = 140))
        assertThat(reader.since(0L).map { it.glucoseMgdl }).containsExactly(110, 140).inOrder()
    }

    @Test
    fun betweenGivesTheReadingsOfTheRangeWithBothEndsIncluded() {
        store(
            row(99, 5_940_000L, mgdl = 100),
            row(100, 6_000_000L, mgdl = 110),
            row(101, 6_060_000L, mgdl = 120),
            row(102, 6_120_000L, mgdl = 130),
        )
        assertThat(reader.between(6_000_000L, 6_060_000L).map { it.glucoseMgdl }).containsExactly(110, 120).inOrder()
    }

    @Test
    fun betweenSkipsRowsThatAreNotShown() {
        store(row(100, 6_000_000L, mgdl = null), row(101, 6_060_000L, usable = false), row(102, 6_120_000L, mgdl = 130))
        assertThat(reader.between(0L, Long.MAX_VALUE).map { it.glucoseMgdl }).containsExactly(130)
    }

    @Test
    fun theOldestTimeIsThatOfTheOldestShownReading() {
        assertThat(reader.oldestTimestampMs()).isNull()
        store(row(99, 5_940_000L, usable = false), row(100, 6_000_000L), row(101, 6_060_000L))
        assertThat(reader.oldestTimestampMs()).isEqualTo(6_000_000L)
    }

    @Test
    fun theFactoryGivesAReaderOfTheAppDatabase() {
        val app = RuntimeEnvironment.getApplication()
        // The app database refuses queries on the main thread.
        val newest = java.util.concurrent.Executors.newSingleThreadExecutor()
            .submit<Libre3DisplayReading?> { Libre3StoreFactory.readingsReader(app).newest() }.get()
        assertThat(newest).isNull()
    }
}
