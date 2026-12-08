// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP12c). Fixed screen states for the screen tests and the store screenshots.
package io.github.muelli.freistil

import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3GraphPoint
import io.github.muelli.freistil.ui.Libre3HomeUi
import io.github.muelli.freistil.ui.Libre3NoteMark
import kotlin.math.roundToInt
import kotlin.math.sin

object HomeSamples {
    // 2027-01-15 12:00 UTC.
    private const val NOW = 1_800_014_400_000L
    private const val SPAN = 12 * 60 * 60_000L

    // A smooth curve, one point every 5 minutes, ending [endAgoMinutes] before NOW.
    private fun curve(endAgoMinutes: Int): List<Libre3GraphPoint> =
        (0..143).map { i -> NOW - SPAN + i * 5 * 60_000L }
            .filter { it <= NOW - endAgoMinutes * 60_000L }
            .map { t -> Libre3GraphPoint(t, (125 + 45 * sin((t - NOW) / 7_200_000.0)).roundToInt()) }

    val fresh = Libre3HomeUi(
        hasSensor = true,
        phase = Phase.READY,
        value = "123",
        unit = Libre3GlucoseUnit.MGDL,
        trend = Libre3Trend.RISING,
        ageMinutes = 2,
        stale = false,
        warmupRemainingMinutes = null,
        graph = curve(2),
        graphFromMs = NOW - SPAN,
        graphToMs = NOW,
        target = 70..180,
        noteMarks = listOf(
            Libre3NoteMark(NOW - 3 * 60 * 60_000L, Libre3NoteKind.FOOD),
            Libre3NoteMark(NOW - 170 * 60_000L, Libre3NoteKind.RAPID_INSULIN),
        ),
    )

    val stale = fresh.copy(value = null, trend = null, ageMinutes = 14, stale = true, graph = curve(14))

    val warmup = fresh.copy(
        phase = Phase.WARMING,
        value = null,
        trend = null,
        ageMinutes = null,
        stale = true,
        warmupRemainingMinutes = 42,
        graph = emptyList(),
    )

    val error = stale.copy(phase = Phase.FAILED, ageMinutes = 25, graph = curve(25))

    val noSensor = fresh.copy(
        hasSensor = false,
        phase = Phase.IDLE,
        value = null,
        trend = null,
        ageMinutes = null,
        stale = true,
        graph = emptyList(),
    )
}
