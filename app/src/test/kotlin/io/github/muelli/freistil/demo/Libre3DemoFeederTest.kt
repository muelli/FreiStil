// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP25a, rule 3). Read-only for the implementing worker.
package io.github.muelli.freistil.demo

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import org.junit.Test
import java.time.ZoneId

class Libre3DemoFeederTest {

    private companion object {
        const val ANCHOR = 1_780_000_000_000L
        const val MIN = 60_000L
        val ZONE: ZoneId = ZoneId.of("Europe/Berlin")
    }

    private data class Row(val serial: String, val activatedAtMs: Long, val wear: Int, val warmup: Int, val reading: Libre3GlucoseReading) {
        val timeMs get() = activatedAtMs + reading.lifeCount * MIN
    }

    private val rows = mutableListOf<Row>()
    private var transactions = 0
    private var writesOutside = 0
    private var inTransaction = false

    private val feeder = Libre3DemoFeeder(
        sink = { serial, activated, wear, warmup, reading ->
            if (!inTransaction) writesOutside++
            val dup = rows.any { it.serial == serial && it.reading.lifeCount == reading.lifeCount }
            if (!dup) rows += Row(serial, activated, wear, warmup, reading)
            !dup
        },
        newestLifeCount = { serial -> rows.filter { it.serial == serial }.maxOfOrNull { it.reading.lifeCount } },
        zone = ZONE,
        transaction = { block ->
            transactions++
            inTransaction = true
            try { block() } finally { inTransaction = false }
        },
    )

    // What the store must hold after a fill up to [now]: every reading minute in the window.
    private fun expectedCount(now: Long): Int {
        val from = ANCHOR - Libre3DemoData.HISTORY_MS
        var n = 0
        for (i in Libre3DemoData.sensorIndex(ANCHOR, from)..Libre3DemoData.sensorIndex(ANCHOR, now)) {
            val s = Libre3DemoData.sensor(ANCHOR, i)
            for (life in 0 until Libre3DemoData.WEAR_MINUTES) {
                val t = s.activatedAtMs + life * MIN
                if (t in from..now && Libre3DemoData.reading(s, t, ZONE) != null) n++
            }
        }
        return n
    }

    @Test
    fun `first fill writes the whole window once in one transaction`() {
        val written = feeder.fillUpTo(ANCHOR, ANCHOR)
        assertThat(written).isEqualTo(expectedCount(ANCHOR))
        assertThat(rows).hasSize(written)
        assertThat(transactions).isEqualTo(1)
        assertThat(writesOutside).isEqualTo(0)
        assertThat(rows.minOf { it.timeMs }).isAtLeast(ANCHOR - Libre3DemoData.HISTORY_MS)
        assertThat(rows.maxOf { it.timeMs }).isAtMost(ANCHOR)
        assertThat(rows.maxOf { it.timeMs }).isGreaterThan(ANCHOR - MIN)
    }

    @Test
    fun `a second fill at the same time writes nothing`() {
        feeder.fillUpTo(ANCHOR, ANCHOR)
        assertThat(feeder.fillUpTo(ANCHOR, ANCHOR)).isEqualTo(0)
    }

    @Test
    fun `five minutes later five rows follow`() {
        feeder.fillUpTo(ANCHOR, ANCHOR)
        val before = rows.size
        assertThat(feeder.fillUpTo(ANCHOR, ANCHOR + 5 * MIN)).isEqualTo(5)
        assertThat(rows.size - before).isEqualTo(5)
    }

    @Test
    fun `the window holds two sensors with the warm-up gap between`() {
        feeder.fillUpTo(ANCHOR, ANCHOR)
        val cur = Libre3DemoData.sensor(ANCHOR, 0)
        assertThat(rows.map { it.serial }.toSet()).containsExactly("DEMO000999", "DEMO001000")
        val old = rows.filter { it.serial == "DEMO000999" }.maxOf { it.timeMs }
        val new = rows.filter { it.serial == "DEMO001000" }.minOf { it.timeMs }
        assertThat(old).isLessThan(cur.activatedAtMs)
        assertThat(new).isEqualTo(cur.activatedAtMs + Libre3DemoData.WARMUP_MINUTES * MIN)
    }

    @Test
    fun `rows carry the sensor, wear and warm-up the screen needs`() {
        feeder.fillUpTo(ANCHOR, ANCHOR)
        for (row in rows.filter { it.serial == "DEMO001000" }) {
            assertThat(row.activatedAtMs).isEqualTo(Libre3DemoData.sensor(ANCHOR, 0).activatedAtMs)
            assertThat(row.wear).isEqualTo(Libre3DemoData.WEAR_MINUTES)
            assertThat(row.warmup).isEqualTo(Libre3DemoData.WARMUP_MINUTES)
            assertThat(row.reading.glucoseMgdl).isEqualTo(Libre3DemoData.glucoseAt(row.timeMs, ZONE))
        }
    }

    @Test
    fun `a fill after a sensor change starts the new sensor after its warm-up`() {
        val next = Libre3DemoData.sensor(ANCHOR, 1)
        feeder.fillUpTo(ANCHOR, next.activatedAtMs - MIN)
        assertThat(feeder.fillUpTo(ANCHOR, next.activatedAtMs + 30 * MIN)).isEqualTo(0)
        assertThat(feeder.fillUpTo(ANCHOR, next.activatedAtMs + 62 * MIN)).isEqualTo(3)
        assertThat(rows.filter { it.serial == next.serial }.map { it.reading.lifeCount }).containsExactly(60, 61, 62)
    }
}
