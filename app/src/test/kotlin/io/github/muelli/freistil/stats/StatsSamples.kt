// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP41). Shared by the phone and desktop screenshots. Read-only for workers.
package io.github.muelli.freistil.stats

object StatsSamples {

    // A sample week: higher after meals, lower at night.
    private val median = listOf(
        112, 108, 104, 100, 98, 102, 118, 150, 168, 152, 134, 126,
        142, 170, 160, 140, 128, 124, 150, 178, 166, 146, 130, 118,
    )

    val week = Libre3StatsData(
        lowMgdl = 70.0,
        highMgdl = 180.0,
        readingCount = 10_080,
        availableDays = 7.0,
        averageMgdl = 138.0,
        medianMgdl = 132.0,
        standardDeviationMgdl = 42.0,
        coefficientOfVariation = 30.4,
        gmiPercent = 6.61,
        tightRangePercent = 52.0,
        tir = Libre3TirBreakdown(veryLow = 0.5, low = 2.5, inRange = 76.0, high = 17.0, veryHigh = 4.0),
        activePercent = 96,
        lowEvents = listOf(
            Libre3LowEpisode(1_796_267_400_000L, 1_796_268_600_000L),
            Libre3LowEpisode(1_796_532_000_000L, 1_796_533_800_000L),
        ),
        veryLowEvents = listOf(Libre3LowEpisode(1_796_436_000_000L, 1_796_436_960_000L)),
        hourlyPercentiles = median.mapIndexed { h, m ->
            val v = m.toDouble()
            Libre3HourlyPercentile(h, v - 38, v - 18, v, v + 22, v + 55)
        },
    )
}
