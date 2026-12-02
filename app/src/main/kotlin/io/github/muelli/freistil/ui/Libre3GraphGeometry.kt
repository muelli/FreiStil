// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.ui

import kotlin.math.abs

/** Pure geometry for the graph: time to x, nearest point, stepping and panning (D48). */
object Libre3GraphGeometry {
    // D48: within one minute of now the view is live.
    const val LIVE_TOLERANCE_MS = 60_000L

    // D49: lead choice. A pinch must change the finger distance by a quarter.
    const val ZOOM_IN_FACTOR = 1.25f
    const val ZOOM_OUT_FACTOR = 0.8f

    /** The time at horizontal position [x]. [x] is clamped to the width. */
    fun timeAt(x: Float, width: Float, fromMs: Long, toMs: Long): Long {
        val fraction = if (width > 0f) x.coerceIn(0f, width) / width else 0f
        return fromMs + Math.round((toMs - fromMs) * fraction.toDouble())
    }

    /** The horizontal position of [timeMs]. The inverse of [timeAt]. */
    fun xAt(timeMs: Long, width: Float, fromMs: Long, toMs: Long): Float {
        if (toMs == fromMs) return 0f
        return (timeMs - fromMs).toFloat() / (toMs - fromMs).toFloat() * width
    }

    /** The point nearest in time to [timeMs]. On a tie, the earlier point. */
    fun nearest(points: List<Libre3GraphPoint>, timeMs: Long): Libre3GraphPoint? =
        points.minWithOrNull(
            compareBy<Libre3GraphPoint> { abs(it.timestampMs - timeMs) }.thenBy { it.timestampMs },
        )

    /**
     * The point after or before [current]. [points] are oldest first.
     *
     * Without a [current], the newest point is used. A [current] that is not in
     * [points] starts at its nearest point. At the ends, the step stays on the end.
     */
    fun step(points: List<Libre3GraphPoint>, current: Libre3GraphPoint?, forward: Boolean): Libre3GraphPoint? {
        if (points.isEmpty()) return null
        if (current == null) return points.last()
        val index = points.indexOf(current).takeIf { it >= 0 }
            ?: points.indexOf(nearest(points, current.timestampMs) ?: return null)
        val next = if (forward) index + 1 else index - 1
        return points[next.coerceIn(0, points.lastIndex)]
    }

    /**
     * Moves the window by [deltaMs]. A positive delta moves back in time.
     *
     * The end stays between the oldest reading plus the span and now. Within
     * [LIVE_TOLERANCE_MS] of now the window is live again (endMs null).
     */
    fun pan(window: Libre3GraphWindow, deltaMs: Long, nowMs: Long, oldestMs: Long?): Libre3GraphWindow {
        val lowest = if (oldestMs == null) nowMs else minOf(oldestMs + window.span.ms, nowMs)
        val newEnd = ((window.endMs ?: nowMs) - deltaMs).coerceIn(lowest, nowMs)
        val live = newEnd >= nowMs - LIVE_TOLERANCE_MS
        return Libre3GraphWindow(window.span, if (live) null else newEnd)
    }

    /**
     * Moves to the next span (D49). [zoomIn] picks the smaller span. The time at [centreMs]
     * keeps its share of the window, if the scroll limits allow it.
     *
     * At the smallest span zooming in does nothing. At the largest, zooming out does nothing.
     */
    fun zoom(
        window: Libre3GraphWindow,
        zoomIn: Boolean,
        centreMs: Long,
        nowMs: Long,
        oldestMs: Long?,
    ): Libre3GraphWindow {
        val spans = Libre3GraphSpan.entries
        val next = if (zoomIn) spans.indexOf(window.span) - 1 else spans.indexOf(window.span) + 1
        if (next !in spans.indices) return window
        val end = window.endMs ?: nowMs
        val from = end - window.span.ms
        val centre = centreMs.coerceIn(from, end)
        // The share of the window left of the centre. The new window keeps this share.
        val fraction = (centre - from).toDouble() / window.span.ms
        val newSpan = spans[next]
        val newEnd = centre + Math.round((1 - fraction) * newSpan.ms)
        return pan(Libre3GraphWindow(newSpan, newEnd), 0L, nowMs, oldestMs)
    }
}
