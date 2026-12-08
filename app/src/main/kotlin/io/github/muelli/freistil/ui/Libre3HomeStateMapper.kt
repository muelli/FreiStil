// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import java.util.Locale
import kotlin.math.ceil

object Libre3HomeStateMapper {
    // PLAN WP12: hide the number after 6 minutes without data.
    const val STALE_AFTER_MS = 6 * 60_000L

    // Default graph span, decided by the lead for WP12.
    const val GRAPH_SPAN_MS = 12 * 60 * 60_000L

    fun map(
        hasSensor: Boolean,
        warmup: Libre3WarmupState,
        newest: Libre3DisplayReading?,
        history: List<Libre3DisplayReading>,
        nowMs: Long,
        unit: Libre3GlucoseUnit,
        locale: Locale,
        window: Libre3GraphWindow = Libre3GraphWindow.LIVE_12H,
        oldestMs: Long? = null,
        others: List<Libre3GraphPoint> = emptyList(),
        sensorEndsAtMs: Long? = null,
        target: IntRange? = null,
        notes: List<Libre3Note> = emptyList(),
    ): Libre3HomeUi {
        val ageMs = newest?.let { nowMs - it.timestampMs }
        val stale = ageMs == null || ageMs >= STALE_AFTER_MS
        val warming = warmup.phase == Libre3WarmupState.Phase.WARMING
        val visible = hasSensor && !stale && !warming

        val shown = if (visible) newest else null
        val value = shown?.let { Libre3GlucoseFormat.format(it.glucoseMgdl, unit, locale) }
        val trend = trendOf(shown?.trendArrowName)
        val ageMinutes = ageMs?.let { (it / 60_000L).coerceAtLeast(0L).toInt() }
        val warmupLeft = warmup.remainingMs
        val warmupRemainingMinutes = if (warming && warmupLeft != null) {
            ceil(warmupLeft / 60_000.0).toInt()
        } else {
            null
        }

        val graphToMs = window.endMs?.coerceAtMost(nowMs) ?: nowMs
        val graphFromMs = graphToMs - window.span.ms
        val graph = if (hasSensor) {
            history
                .filter { it.timestampMs in graphFromMs..graphToMs }
                .sortedBy { it.timestampMs }
                .map { Libre3GraphPoint(it.timestampMs, it.glucoseMgdl) }
        } else {
            emptyList()
        }
        // Same window as the own points.
        val otherGraph = if (hasSensor) {
            others
                .filter { it.timestampMs in graphFromMs..graphToMs }
                .sortedBy { it.timestampMs }
        } else {
            emptyList()
        }

        // Only window notes are marks.
        val noteMarks = if (hasSensor) {
            notes
                .filter { it.timestampMs in graphFromMs..graphToMs }
                .sortedBy { it.timestampMs }
                .map { Libre3NoteMark(it.timestampMs, it.kind) }
        } else {
            emptyList()
        }

        val sensorRemainingMinutes = if (hasSensor && sensorEndsAtMs != null) {
            Libre3SensorLife.remainingMinutes(sensorEndsAtMs, nowMs)
        } else {
            null
        }

        return Libre3HomeUi(
            hasSensor = hasSensor,
            phase = warmup.phase,
            value = value,
            unit = unit,
            trend = trend,
            ageMinutes = ageMinutes,
            stale = stale,
            warmupRemainingMinutes = warmupRemainingMinutes,
            graph = graph,
            graphFromMs = graphFromMs,
            graphToMs = graphToMs,
            graphSpan = window.span,
            graphLive = window.endMs == null,
            oldestMs = oldestMs,
            nowMs = nowMs,
            otherGraph = otherGraph,
            sensorRemainingMinutes = sensorRemainingMinutes,
            target = if (hasSensor) target else null,
            noteMarks = noteMarks,
        )
    }

    private fun trendOf(arrowName: String?): Libre3Trend? =
        Libre3Trend.values().firstOrNull {
            it != Libre3Trend.NOT_DETERMINED && it != Libre3Trend.UNKNOWN &&
                it.arrowName == arrowName
        }
}
