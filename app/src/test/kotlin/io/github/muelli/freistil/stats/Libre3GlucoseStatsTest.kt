// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP32a, rule 3). Read-only for the implementing worker.
// D87: statistics as in AndroidAPS-pr5446@1d4cb5d:ui/src/commonMain/kotlin/app/aaps/ui/compose/stats/AgpStatsData.kt:96-182.
// Expected values follow the formulas of that file; the cases are the lead's own.
package io.github.muelli.freistil.stats

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.sqrt

class Libre3GlucoseStatsTest {

    private companion object {
        const val T0 = 1_800_000_000_000L
        const val MINUTE = 60_000L
    }

    private fun points(vararg mgdl: Double, stepMs: Long = MINUTE) =
        mgdl.mapIndexed { i, v -> Libre3StatsPoint(T0 + i * stepMs, v) }

    @Test
    fun noPointsGiveEmptyStatistics() {
        val data = Libre3GlucoseStats.calculate(emptyList(), lowMgdl = 70.0, highMgdl = 180.0)
        assertThat(data).isEqualTo(Libre3StatsData(lowMgdl = 70.0, highMgdl = 180.0))
        assertThat(data.readingCount).isEqualTo(0)
    }

    @Test
    fun valuesBelow39AreLeftOut() {
        val data = Libre3GlucoseStats.calculate(points(38.0, 100.0), 70.0, 180.0)
        assertThat(data.readingCount).isEqualTo(1)
        assertThat(data.averageMgdl).isEqualTo(100.0)
    }

    @Test
    fun oneValueInEachBand() {
        // 50 very low, 60 low, 120 in range, 200 high, 300 very high.
        val data = Libre3GlucoseStats.calculate(points(50.0, 60.0, 120.0, 200.0, 300.0), 70.0, 180.0)
        assertThat(data.tir).isEqualTo(Libre3TirBreakdown(20.0, 20.0, 20.0, 20.0, 20.0))
        assertThat(data.tightRangePercent).isEqualTo(20.0)
        assertThat(data.averageMgdl).isEqualTo(146.0)
        assertThat(data.medianMgdl).isEqualTo(120.0)
        assertThat(data.gmiPercent).isWithin(1e-9).of(3.31 + 0.02392 * 146.0)
    }

    @Test
    fun theLimitsThemselvesAreInRange() {
        val data = Libre3GlucoseStats.calculate(points(70.0, 180.0), 70.0, 180.0)
        assertThat(data.tir.inRange).isEqualTo(100.0)
    }

    @Test
    fun sdAndCvUseThePopulationFormula() {
        val data = Libre3GlucoseStats.calculate(points(100.0, 200.0), 70.0, 180.0)
        assertThat(data.standardDeviationMgdl).isWithin(1e-9).of(sqrt(((50.0 * 50.0) * 2) / 2))
        assertThat(data.coefficientOfVariation).isWithin(1e-9).of(50.0 / 150.0 * 100.0)
    }

    @Test
    fun theMedianOfAnEvenCountInterpolates() {
        val data = Libre3GlucoseStats.calculate(points(100.0, 110.0, 130.0, 160.0), 70.0, 180.0)
        assertThat(data.medianMgdl).isWithin(1e-9).of(120.0)
    }

    @Test
    fun theOrderOfTheInputDoesNotMatter() {
        val forward = Libre3GlucoseStats.calculate(points(100.0, 150.0, 200.0), 70.0, 180.0)
        val backward = Libre3GlucoseStats.calculate(points(100.0, 150.0, 200.0).reversed(), 70.0, 180.0)
        assertThat(backward).isEqualTo(forward)
    }

    @Test
    fun oneDayOfMinuteReadingsIsOneDay() {
        val day = (0 until 1440).map { Libre3StatsPoint(T0 + it * MINUTE, 120.0) }
        val data = Libre3GlucoseStats.calculate(day, 70.0, 180.0)
        assertThat(data.availableDays).isWithin(1e-9).of(1.0)
    }

    @Test
    fun aGapDoesNotCountAsData() {
        // Two hours of minute readings, ten days apart: about 2/24 of a day of data.
        val first = (0 until 60).map { Libre3StatsPoint(T0 + it * MINUTE, 120.0) }
        val second = (0 until 60).map { Libre3StatsPoint(T0 + 10 * 1440 * MINUTE + it * MINUTE, 120.0) }
        val data = Libre3GlucoseStats.calculate(first + second, 70.0, 180.0)
        assertThat(data.availableDays).isWithin(1e-9).of(120.0 / 1440.0)
    }

    @Test
    fun gmiAlsoInMmolPerMol() {
        // The AAPS conversion (AgpStatsData.kt hba1cMmolMol): round((percent - 2.15) * 10.929).
        assertThat(Libre3GlucoseStats.hba1cMmolMol(7.0)).isEqualTo(53)
        assertThat(Libre3GlucoseStats.hba1cMmolMol(5.0)).isEqualTo(31)
    }

    @Test
    fun theRangesStartWhereAapsStartsThem() {
        val now = T0
        assertThat(Libre3StatsRange.HOURS_24.startTime(now, java.time.ZoneOffset.UTC)).isEqualTo(now - 24 * 60 * MINUTE)
        assertThat(Libre3StatsRange.DAYS_7.startTime(now, java.time.ZoneOffset.UTC)).isEqualTo(now - 7 * 1440 * MINUTE)
        assertThat(Libre3StatsRange.DAYS_30.startTime(now, java.time.ZoneOffset.UTC)).isEqualTo(now - 30 * 1440 * MINUTE)
        assertThat(Libre3StatsRange.DAYS_90.startTime(now, java.time.ZoneOffset.UTC)).isEqualTo(now - 90 * 1440 * MINUTE)
        // 1_800_000_000_000 ms is 2027-01-15T08:00:00Z, so today starts 8 hours earlier in UTC.
        assertThat(Libre3StatsRange.TODAY.startTime(now, java.time.ZoneOffset.UTC)).isEqualTo(now - 8 * 60 * MINUTE)
    }
}
