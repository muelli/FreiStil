// SPDX-License-Identifier: AGPL-3.0-or-later
// WP46a, D109: one 24-hour curve per local day of the statistics range.
package io.github.muelli.freistil.stats

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// One local day. startMs is the local midnight of date.
data class Libre3StatsDay(val date: LocalDate, val startMs: Long, val points: List<Libre3StatsPoint>)

// Days, newest first. Days without points stay.
fun Libre3GlucoseStats.dailyCurves(
    points: List<Libre3StatsPoint>,
    startMs: Long,
    nowMs: Long,
    zone: ZoneId,
): List<Libre3StatsDay> {
    val pointsByDate = points
        .groupBy { Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate() }
    val first = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()
    val last = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return generateSequence(last) { it.minusDays(1) }
        .takeWhile { !it.isBefore(first) }
        .map { date ->
            Libre3StatsDay(
                date = date,
                startMs = date.atStartOfDay(zone).toInstant().toEpochMilli(),
                points = pointsByDate[date].orEmpty().sortedBy { it.timestampMs },
            )
        }
        .toList()
}
