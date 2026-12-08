// SPDX-License-Identifier: AGPL-3.0-or-later
// WP46b, D113: low events and the share of time with a sensor reading.
package io.github.muelli.freistil.stats

import kotlin.math.roundToInt

data class Libre3LowEpisode(val startMs: Long, val endMs: Long) {
    // Whole minutes of the event.
    val minutes: Int get() = ((endMs - startMs) / MINUTE_MS).toInt()
}

object Libre3LowEvents {
    const val LOW_MGDL = 70.0
    const val VERY_LOW_MGDL = 54.0
    const val MIN_MINUTES = 15

    // Sorted points, oldest first. Points at or above the level end an event.
    fun episodes(points: List<Libre3StatsPoint>, levelMgdl: Double): List<Libre3LowEpisode> {
        val result = mutableListOf<Libre3LowEpisode>()
        var start: Long? = null
        var lastBelow = 0L
        var recoveryStart: Long? = null
        var previous: Long? = null

        fun close(end: Long) {
            val begin = start ?: return
            if (end - begin >= MIN_MINUTES * MINUTE_MS) result.add(Libre3LowEpisode(begin, end))
            start = null
            recoveryStart = null
        }

        for (point in points.sortedBy { it.timestampMs }) {
            val time = point.timestampMs
            val gap = previous?.let { time - it }
            // A long gap ends the open event.
            if (start != null && gap != null && gap > MAX_GAP_MS) {
                close(recoveryStart ?: lastBelow)
            }
            previous = time
            if (point.mgdl < levelMgdl) {
                if (start == null) start = time
                lastBelow = time
                recoveryStart = null
            } else if (start != null) {
                val recovery = recoveryStart ?: time.also { recoveryStart = it }
                // A 15 minute recovery ends the event at its start.
                if (time - recovery >= MIN_MINUTES * MINUTE_MS) close(recovery)
            }
        }
        start?.let { close(recoveryStart ?: lastBelow) }
        return result
    }
}

object Libre3SensorUsage {
    private const val SLOT_MS = 5 * MINUTE_MS

    // Share of 5-minute slots from startMs to nowMs that hold a reading.
    fun activePercent(points: List<Libre3StatsPoint>, startMs: Long, nowMs: Long): Int? {
        val count = (nowMs - startMs + SLOT_MS - 1) / SLOT_MS
        if (count <= 0) return null
        val filled = points
            .filter { it.timestampMs in startMs..nowMs }
            .map { minOf((it.timestampMs - startMs) / SLOT_MS, count - 1) }
            .toSet()
            .size
        return (100.0 * filled / count).roundToInt()
    }
}

private const val MINUTE_MS = 60_000L
private const val MAX_GAP_MS = 15 * MINUTE_MS
