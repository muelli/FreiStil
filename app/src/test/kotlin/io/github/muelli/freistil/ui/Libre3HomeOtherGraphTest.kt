// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19b, rule 3). Read-only for the implementing worker.
// D57: other apps' glucose goes into the home state as a second graph line, only for the window
// and only when a sensor is stored (without one the home screen shows only the scan prompt).
package io.github.muelli.freistil.ui

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import io.github.muelli.freistil.store.readings.Libre3ReadingsReader
import java.util.Locale
import org.junit.Test

class Libre3HomeOtherGraphTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }

    private val ready = Libre3WarmupState(Phase.READY)
    private val own = listOf(Libre3DisplayReading(NOW - 2 * MINUTE, 123, "Flat"))

    private fun map(hasSensor: Boolean, others: List<Libre3GraphPoint>, window: Libre3GraphWindow) =
        Libre3HomeStateMapper.map(
            hasSensor, ready, own.first(), own, NOW, Libre3GlucoseUnit.MGDL, Locale.US, window, NOW - 2 * MINUTE,
            others,
        )

    @Test
    fun theMapperKeepsOtherPointsInTheWindowOldestFirst() {
        val others = listOf(
            Libre3GraphPoint(NOW - 10 * MINUTE, 130),
            Libre3GraphPoint(NOW - 13 * HOUR, 99),
            Libre3GraphPoint(NOW - 20 * MINUTE, 120),
        )
        assertThat(map(true, others, Libre3GraphWindow.LIVE_12H).otherGraph).containsExactly(
            Libre3GraphPoint(NOW - 20 * MINUTE, 120),
            Libre3GraphPoint(NOW - 10 * MINUTE, 130),
        ).inOrder()
    }

    @Test
    fun withoutASensorThereIsNoOtherLine() {
        val others = listOf(Libre3GraphPoint(NOW - 10 * MINUTE, 130))
        assertThat(map(false, others, Libre3GraphWindow.LIVE_12H).otherGraph).isEmpty()
    }

    @Test
    fun theMapperDefaultsToNoOtherLine() {
        val ui = Libre3HomeStateMapper.map(true, ready, own.first(), own, NOW, Libre3GlucoseUnit.MGDL, Locale.US)
        assertThat(ui.otherGraph).isEmpty()
    }

    private class OneRowReader(val rows: List<Libre3DisplayReading>) : Libre3ReadingsReader {
        override fun newest() = rows.maxByOrNull { it.timestampMs }
        override fun since(fromMs: Long): List<Libre3DisplayReading> = error("not used")
        override fun between(fromMs: Long, toMs: Long) = rows.filter { it.timestampMs in fromMs..toMs }
        override fun oldestTimestampMs() = rows.minOfOrNull { it.timestampMs }
    }

    @Test
    fun theModelAsksForTheWindowOfTheGraph() {
        val asked = mutableListOf<Triple<Long, Long, Long>>()
        val model = Libre3HomeModel(
            OneRowReader(own), { true }, { ready }, { Libre3GlucoseUnit.MGDL }, { Locale.US },
            others = { from, to, now ->
                asked += Triple(from, to, now)
                listOf(Libre3GraphPoint(NOW - 5 * MINUTE, 140))
            },
        )
        val window = Libre3GraphWindow(Libre3GraphSpan.H6, NOW - HOUR)
        val ui = model.current(NOW, window)
        assertThat(asked).containsExactly(Triple(NOW - 7 * HOUR, NOW - HOUR, NOW))
        assertThat(ui.otherGraph).isEmpty() // NOW - 5 min lies after the window end.
    }

    @Test
    fun theModelDoesNotAskWithoutASensor() {
        var asked = 0
        val model = Libre3HomeModel(
            OneRowReader(own), { false }, { ready }, { Libre3GlucoseUnit.MGDL }, { Locale.US },
            others = { _, _, _ ->
                asked++
                emptyList()
            },
        )
        model.current(NOW)
        assertThat(asked).isEqualTo(0)
    }
}
