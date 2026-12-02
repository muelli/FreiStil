// SPDX-License-Identifier: AGPL-3.0-or-later
// The home model reads the store, the sensor phase and the settings, and gives them to the mapper.
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.store.readings.Libre3ReadingsReader
import java.util.Locale

class Libre3HomeModel(
    private val reader: Libre3ReadingsReader,
    private val hasSensor: () -> Boolean,
    private val warmup: () -> Libre3WarmupState,
    private val unit: () -> Libre3GlucoseUnit,
    private val locale: () -> Locale,
) {

    /**
     * The home screen state at [nowMs].
     *
     * It reads the store, so call it off the main thread.
     */
    fun current(nowMs: Long): Libre3HomeUi {
        val sensor = hasSensor()
        val phase = warmup()
        val glucoseUnit = unit()
        val lang = locale()
        val newest = if (sensor) reader.newest() else null
        val history = if (sensor) {
            reader.since(nowMs - Libre3HomeStateMapper.GRAPH_SPAN_MS)
        } else {
            emptyList()
        }
        return Libre3HomeStateMapper.map(sensor, phase, newest, history, nowMs, glucoseUnit, lang)
    }
}
