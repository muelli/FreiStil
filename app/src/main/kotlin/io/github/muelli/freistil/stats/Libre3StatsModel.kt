// SPDX-License-Identifier: AGPL-3.0-or-later
// WP32b, D87: the statistics of one range, from the usable stored rows and the alarm limits.
package io.github.muelli.freistil.stats

import io.github.muelli.freistil.store.readings.Libre3StoredReading
import java.time.ZoneId

class Libre3StatsModel(
    private val rows: () -> List<Libre3StoredReading>,
    private val limits: () -> Pair<Double, Double>,
    private val nowMs: () -> Long,
    private val zone: ZoneId,
) {

    fun load(range: Libre3StatsRange): Libre3StatsData {
        val now = nowMs()
        val start = range.startTime(now, zone)
        // Rows without a value, rows not usable and future rows do not count.
        val points = rows().mapNotNull { row ->
            val mgdl = row.glucoseMgdl
            if (!row.usable || mgdl == null || row.timestampMs !in start..now) {
                null
            } else {
                Libre3StatsPoint(row.timestampMs, mgdl.toDouble())
            }
        }
        val (low, high) = limits()
        // Same rows, model zone (D95).
        return Libre3GlucoseStats.calculate(points, low, high)
            .copy(
                hourlyPercentiles = Libre3GlucoseStats.hourlyPercentiles(points, zone),
                days = Libre3GlucoseStats.dailyCurves(points, start, now, zone),
                lowEvents = Libre3LowEvents.episodes(points, Libre3LowEvents.LOW_MGDL),
                veryLowEvents = Libre3LowEvents.episodes(points, Libre3LowEvents.VERY_LOW_MGDL),
                activePercent = Libre3SensorUsage.activePercent(points, start, now),
            )
    }
}
