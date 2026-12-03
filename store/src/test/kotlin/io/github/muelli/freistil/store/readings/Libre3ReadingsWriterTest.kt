// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP25b).
package io.github.muelli.freistil.store.readings

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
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
class Libre3ReadingsWriterTest {

    private companion object {
        const val SERIAL = "DEMO001000"
        const val ACTIVATED = 1_700_000_000_000L
    }

    private lateinit var db: Libre3ReadingsDatabase
    private lateinit var writer: Libre3ReadingsWriter

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        writer = Libre3ReadingsWriter(db)
    }

    @After
    fun close() = db.close()

    private fun reading(lifeCount: Int) = Libre3GlucoseReading(
        lifeCount = lifeCount,
        glucoseMgdl = 120,
        uncappedGlucoseMgdl = 120,
        rateOfChangeMgdlPerMinute = 0.0,
        trend = Libre3Trend.STABLE,
        sensorCondition = Libre3SensorCondition.OK,
        dataQualityGood = true,
        actionable = true,
        trendAndStatusByte = 0,
    )

    @Test
    fun rowsWrittenInOneTransactionAreStored() {
        assertThat(writer.newestLifeCount(SERIAL)).isNull()
        writer.inTransaction {
            for (life in 60..99) writer.repository.addRealtime(SERIAL, ACTIVATED, 21600, 60, reading(life))
        }
        assertThat(db.readings().count()).isEqualTo(40)
        assertThat(writer.newestLifeCount(SERIAL)).isEqualTo(99)
    }

    @Test
    fun aFailedBlockStoresNothing() {
        runCatching {
            writer.inTransaction {
                writer.repository.addRealtime(SERIAL, ACTIVATED, 21600, 60, reading(60))
                error("stop")
            }
        }
        assertThat(db.readings().count()).isEqualTo(0)
    }
}
