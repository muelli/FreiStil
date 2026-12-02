// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP12b). The implementing workers do not change this file.
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.parse.Libre3Trend

/** The unit the user selects for glucose values. */
enum class Libre3GlucoseUnit { MGDL, MMOL }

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
)
