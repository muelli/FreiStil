// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP36a, rule 3). Read-only for the implementing worker.
// D95: hourly percentiles by local hour and the AGP y axis, as AndroidAPS-pr5446@1d4cb5d
// ui/.../compose/stats/AgpStatsData.kt:55-81 and :138-153. Vectors worked by hand from those lines.
package io.github.muelli.freistil.stats

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Test

class Libre3AgpTest {

    private companion object {
        // 2027-01-15 00:00 UTC.
        const val DAY0 = 1_800_000_000_000L - 1_800_000_000_000L % 86_400_000L
        const val HOUR = 3_600_000L
        const val MMOL = 18.01559
    }

    // One reading per value in the UTC hour [hour], five minutes apart, on day [day].
    private fun hourOf(hour: Int, vararg mgdl: Double, day: Int = 0) = mgdl.mapIndexed { i, v ->
        Libre3StatsPoint(DAY0 + day * 24 * HOUR + hour * HOUR + i * 300_000L, v)
    }

    @Test
    fun theFivePercentilesInterpolateBetweenSortedValues() {
        val hours = Libre3GlucoseStats.hourlyPercentiles(hourOf(6, 160.0, 90.0, 140.0, 100.0, 120.0), ZoneOffset.UTC)
        assertThat(hours).containsExactly(Libre3HourlyPercentile(6, 94.0, 100.0, 120.0, 140.0, 152.0))
    }

    @Test
    fun readingsOfOneHourOnDifferentDaysGoTogether() {
        val points = hourOf(6, 100.0) + hourOf(6, 200.0, day = 1) + hourOf(6, 150.0, day = 2)
        val hours = Libre3GlucoseStats.hourlyPercentiles(points, ZoneOffset.UTC)
        assertThat(hours.single().hour).isEqualTo(6)
        assertThat(hours.single().medianMgdl).isEqualTo(150.0)
    }

    @Test
    fun hoursAreSortedAndHoursWithoutReadingsAreLeftOut() {
        val points = hourOf(23, 100.0) + hourOf(0, 110.0) + hourOf(12, 120.0)
        val hours = Libre3GlucoseStats.hourlyPercentiles(points, ZoneOffset.UTC)
        assertThat(hours.map { it.hour }).containsExactly(0, 12, 23).inOrder()
    }

    @Test
    fun theHourIsTheLocalHourOfTheZone() {
        // 06:xx UTC is 07:xx in Berlin in January.
        val hours = Libre3GlucoseStats.hourlyPercentiles(hourOf(6, 100.0), ZoneId.of("Europe/Berlin"))
        assertThat(hours.single().hour).isEqualTo(7)
    }

    @Test
    fun readingsBelowTheValidMinimumDoNotCount() {
        val hours = Libre3GlucoseStats.hourlyPercentiles(hourOf(6, 38.0, 100.0), ZoneOffset.UTC)
        assertThat(hours).containsExactly(Libre3HourlyPercentile(6, 100.0, 100.0, 100.0, 100.0, 100.0))
    }

    @Test
    fun noReadingsGiveNoHours() {
        assertThat(Libre3GlucoseStats.hourlyPercentiles(emptyList(), ZoneOffset.UTC)).isEmpty()
    }

    @Test
    fun theMgdlAxisHasFiveTicksFrom40() {
        assertThat(Libre3GlucoseStats.agpYAxis(180.0, Libre3GlucoseUnit.MGDL))
            .isEqualTo(Libre3AgpYAxis(40.0, 200.0, listOf(200.0, 160.0, 120.0, 80.0, 40.0)))
        assertThat(Libre3GlucoseStats.agpYAxis(251.0, Libre3GlucoseUnit.MGDL))
            .isEqualTo(Libre3AgpYAxis(40.0, 320.0, listOf(320.0, 250.0, 180.0, 110.0, 40.0)))
    }

    @Test
    fun aLowMaximumStillGivesAtLeast100Mgdl() {
        assertThat(Libre3GlucoseStats.agpYAxis(50.0, Libre3GlucoseUnit.MGDL))
            .isEqualTo(Libre3AgpYAxis(40.0, 120.0, listOf(120.0, 100.0, 80.0, 60.0, 40.0)))
    }

    @Test
    fun theMmolAxisHasWholeMmolTicks() {
        val axis = Libre3GlucoseStats.agpYAxis(180.0, Libre3GlucoseUnit.MMOL)
        assertThat(axis.minimumMgdl).isWithin(1e-9).of(2 * MMOL)
        assertThat(axis.maximumMgdl).isWithin(1e-9).of(10 * MMOL)
        val ticks = axis.ticksMgdl.map { it / MMOL }
        listOf(10.0, 8.0, 6.0, 4.0, 2.0).forEachIndexed { i, v -> assertThat(ticks[i]).isWithin(1e-9).of(v) }
    }
}
