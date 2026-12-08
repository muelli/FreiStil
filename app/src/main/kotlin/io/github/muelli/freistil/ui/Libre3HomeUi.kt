// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP12b, WP12h, WP19b). The implementing workers do not change this file.
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.parse.Libre3Trend

/** The unit the user selects for glucose values. */
enum class Libre3GlucoseUnit { MGDL, MMOL }

/** The width of the graph window the user can choose (D48). */
enum class Libre3GraphSpan(val ms: Long) {
    H3(3 * HOUR_MS),
    H6(6 * HOUR_MS),
    H12(12 * HOUR_MS),
    H24(24 * HOUR_MS),
}

private const val HOUR_MS = 3_600_000L

/**
 * The time range the graph shows. [endMs] null means "live": the window ends now and follows
 * new readings. A set [endMs] stays where the user put it (D48).
 */
data class Libre3GraphWindow(val span: Libre3GraphSpan, val endMs: Long?) {
    companion object {
        val LIVE_12H = Libre3GraphWindow(Libre3GraphSpan.H12, null)
    }
}

/** One point of the graph, always in mg/dL. */
data class Libre3GraphPoint(val timestampMs: Long, val glucoseMgdl: Int)

/**
 * All that the home screen shows. [Libre3HomeStateMapper] makes it; the composables only draw it.
 */
data class Libre3HomeUi(
    /** False when no sensor is stored. Then only the scan prompt is shown. */
    val hasSensor: Boolean,
    val phase: Libre3WarmupState.Phase,
    /** The formatted value in [unit], or null when the screen must not show a number. */
    val value: String?,
    val unit: Libre3GlucoseUnit,
    /** Null when the value is hidden or the sensor gave no trend. */
    val trend: Libre3Trend?,
    /** Whole minutes since the newest reading, or null when there is no reading. */
    val ageMinutes: Int?,
    /** True when the newest reading is too old to show its number. */
    val stale: Boolean,
    /** Whole minutes of warm-up left, rounded up. Only set in [Libre3WarmupState.Phase.WARMING]. */
    val warmupRemainingMinutes: Int?,
    val graph: List<Libre3GraphPoint>,
    val graphFromMs: Long,
    val graphToMs: Long,
    val graphSpan: Libre3GraphSpan = Libre3GraphSpan.H12,
    /** True when the window ends now and follows new readings. */
    val graphLive: Boolean = true,
    /** The time of the oldest stored reading, or null. The graph cannot scroll back past it. */
    val oldestMs: Long? = null,
    /** The time this state was made. Scrolling uses it as the live end. */
    val nowMs: Long = graphToMs,
    /** Glucose that other apps wrote to Health Connect, in the window, oldest first (D57). */
    val otherGraph: List<Libre3GraphPoint> = emptyList(),
    /** Whole minutes until the sensor ends, rounded up. Null when the end is not known. */
    val sensorRemainingMinutes: Int? = null,
    /** The target range in mg/dL, drawn as a band. Null when no sensor is stored (D106). */
    val target: IntRange? = null,
    /** The notes in the window, oldest first. The graph draws them as marks. */
    val noteMarks: List<Libre3NoteMark> = emptyList(),
)
