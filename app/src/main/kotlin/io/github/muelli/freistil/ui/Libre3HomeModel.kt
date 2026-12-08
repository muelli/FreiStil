// SPDX-License-Identifier: AGPL-3.0-or-later
// The home model reads the store, the sensor phase and the settings, and gives them to the mapper.
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.readings.Libre3ReadingsReader
import java.util.Locale

class Libre3HomeModel(
    private val reader: Libre3ReadingsReader,
    private val hasSensor: () -> Boolean,
    private val warmup: () -> Libre3WarmupState,
    private val unit: () -> Libre3GlucoseUnit,
    private val locale: () -> Locale,
    // Other apps' glucose for the window (D57). Empty by default.
    private val others: (fromMs: Long, toMs: Long, nowMs: Long) -> List<Libre3GraphPoint> =
        { _, _, _ -> emptyList() },
    // Sensor end in epoch ms. Read only with a sensor.
    private val sensorEndsAtMs: () -> Long? = { null },
    // Target range (D106). Read with a sensor.
    private val target: () -> IntRange? = { null },
    // Notes of the window (D108). Read only with a sensor.
    private val notes: (fromMs: Long, toMs: Long) -> List<Libre3Note> = { _, _ -> emptyList() },
) {

    /**
     * The home screen state at [nowMs].
     *
     * It reads the store, so call it off the main thread.
     */
    fun current(nowMs: Long, window: Libre3GraphWindow = Libre3GraphWindow.LIVE_12H): Libre3HomeUi {
        val sensor = hasSensor()
        val phase = warmup()
        val glucoseUnit = unit()
        val lang = locale()
        val end = window.endMs?.coerceAtMost(nowMs) ?: nowMs
        val newest = if (sensor) reader.newest() else null
        val history = if (sensor) {
            reader.between(end - window.span.ms, end)
        } else {
            emptyList()
        }
        val oldest = if (sensor) reader.oldestTimestampMs() else null
        val otherPoints = if (sensor) others(end - window.span.ms, end, nowMs) else emptyList()
        val endsAt = if (sensor) sensorEndsAtMs() else null
        val range = if (sensor) target() else null
        val windowNotes = if (sensor) notes(end - window.span.ms, end) else emptyList()
        return Libre3HomeStateMapper.map(
            sensor, phase, newest, history, nowMs, glucoseUnit, lang, window, oldest, otherPoints,
            sensorEndsAtMs = endsAt,
            target = range,
            notes = windowNotes,
        )
    }
}
