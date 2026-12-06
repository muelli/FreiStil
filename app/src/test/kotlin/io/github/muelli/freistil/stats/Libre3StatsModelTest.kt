// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP32b, rule 3). Read-only for the implementing worker.
// D87: the statistics use usable stored rows with a value inside the chosen range, and the alarm limits.
package io.github.muelli.freistil.stats

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.readings.Libre3StoredReading
import java.time.ZoneOffset
import org.junit.Test

class Libre3StatsModelTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val HOUR = 3_600_000L
    }

    private fun row(ageMs: Long, mgdl: Int?, usable: Boolean = true) =
        Libre3StoredReading("TEST", 0, NOW - ageMs, mgdl, 0, "REALTIME", null, null, usable)

    private val rows = listOf(
        row(25 * HOUR, 300),           // outside 24 hours
        row(2 * HOUR, 100),
        row(1 * HOUR, 200),
        row(30 * 60_000L, 150, usable = false),
        row(10 * 60_000L, null),
        row(-60_000L, 120),            // in the future, left out
    )

    private fun model(low: Double = 70.0, high: Double = 180.0) = Libre3StatsModel(
        rows = { rows },
        limits = { low to high },
        nowMs = { NOW },
        zone = ZoneOffset.UTC,
    )

    @Test
    fun onlyUsableRowsWithAValueInsideTheRangeCount() {
        val data = model().load(Libre3StatsRange.HOURS_24)
        assertThat(data.readingCount).isEqualTo(2)
        assertThat(data.averageMgdl).isEqualTo(150.0)
    }

    @Test
    fun aLongerRangeTakesTheOlderRow() {
        assertThat(model().load(Libre3StatsRange.DAYS_7).readingCount).isEqualTo(3)
    }

    @Test
    fun theAlarmLimitsAreTheRange() {
        val data = model(low = 110.0, high = 190.0).load(Libre3StatsRange.HOURS_24)
        assertThat(data.lowMgdl).isEqualTo(110.0)
        assertThat(data.highMgdl).isEqualTo(190.0)
        assertThat(data.tir.inRange).isEqualTo(0.0)
        assertThat(data.tir.low).isEqualTo(50.0)
        assertThat(data.tir.high).isEqualTo(50.0)
    }

    // D95 (WP36a): the model adds the hourly percentiles in its zone.
    @Test
    fun theDataHoldTheHourlyPercentilesOfTheCountedRows() {
        val data = model().load(Libre3StatsRange.HOURS_24)
        val expected = Libre3GlucoseStats.hourlyPercentiles(
            listOf(Libre3StatsPoint(NOW - 2 * HOUR, 100.0), Libre3StatsPoint(NOW - HOUR, 200.0)),
            ZoneOffset.UTC,
        )
        assertThat(data.hourlyPercentiles).isEqualTo(expected)
        assertThat(data.hourlyPercentiles).isNotEmpty()
    }
}
