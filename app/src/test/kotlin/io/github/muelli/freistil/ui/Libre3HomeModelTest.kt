// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12d1, rule 3). Read-only for the implementing worker.
// The home model reads the store, the live sensor phase and the settings, and gives them to the mapper.
package io.github.muelli.freistil.ui

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import io.github.muelli.freistil.store.readings.Libre3ReadingsReader
import java.util.Locale
import org.junit.Test

class Libre3HomeModelTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
    }

    private class FakeReader(val rows: List<Libre3DisplayReading>) : Libre3ReadingsReader {
        val sinceAsked = mutableListOf<Long>()
        override fun newest() = rows.maxByOrNull { it.timestampMs }
        override fun since(fromMs: Long): List<Libre3DisplayReading> {
            sinceAsked.add(fromMs)
            return rows.filter { it.timestampMs >= fromMs }.sortedBy { it.timestampMs }
        }
    }

    private val rows = listOf(
        Libre3DisplayReading(NOW - 2 * MINUTE, 123, "Flat"),
        Libre3DisplayReading(NOW - 7 * MINUTE, 118, "Flat"),
    )

    @Test
    fun theModelGivesWhatTheMapperMakesOfTheInputs() {
        val reader = FakeReader(rows)
        val model = Libre3HomeModel(
            reader = reader,
            hasSensor = { true },
            warmup = { Libre3WarmupState(Phase.READY) },
            unit = { Libre3GlucoseUnit.MGDL },
            locale = { Locale.US },
        )
        val expected = Libre3HomeStateMapper.map(
            true, Libre3WarmupState(Phase.READY), rows[0], reader.since(NOW - Libre3HomeStateMapper.GRAPH_SPAN_MS),
            NOW, Libre3GlucoseUnit.MGDL, Locale.US,
        )
        assertThat(model.current(NOW)).isEqualTo(expected)
        assertThat(model.current(NOW).value).isEqualTo("123")
    }

    @Test
    fun theGraphIsReadFromTheStartOfItsSpan() {
        val reader = FakeReader(rows)
        val model = Libre3HomeModel(reader, { true }, { Libre3WarmupState(Phase.READY) }, { Libre3GlucoseUnit.MGDL }, { Locale.US })
        model.current(NOW)
        assertThat(reader.sinceAsked).containsExactly(NOW - Libre3HomeStateMapper.GRAPH_SPAN_MS)
    }

    @Test
    fun theInputsAreReadAgainForEachCall() {
        var unit = Libre3GlucoseUnit.MGDL
        var phase = Phase.READY
        val model = Libre3HomeModel(FakeReader(rows), { true }, { Libre3WarmupState(phase) }, { unit }, { Locale.US })
        assertThat(model.current(NOW).value).isEqualTo("123")
        unit = Libre3GlucoseUnit.MMOL
        assertThat(model.current(NOW).value).isEqualTo("6.8")
        phase = Phase.FAILED
        assertThat(model.current(NOW).phase).isEqualTo(Phase.FAILED)
    }

    @Test
    fun withoutASensorTheStoreIsNotRead() {
        val reader = FakeReader(rows)
        val model = Libre3HomeModel(reader, { false }, { Libre3WarmupState(Phase.IDLE) }, { Libre3GlucoseUnit.MGDL }, { Locale.US })
        val ui = model.current(NOW)
        assertThat(ui.hasSensor).isFalse()
        assertThat(reader.sinceAsked).isEmpty()
    }
}
