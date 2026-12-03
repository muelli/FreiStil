// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP25a, rule 3). Read-only for the implementing worker.
package io.github.muelli.freistil.demo

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.parse.Libre3SensorCondition
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.protocol.parse.toSampleOrNull
import org.junit.Test
import java.time.ZoneId
import kotlin.math.abs

class Libre3DemoDataTest {

    private companion object {
        const val ANCHOR = 1_780_000_000_000L
        const val MIN = 60_000L
        const val WEAR_MS = Libre3DemoData.WEAR_MINUTES * MIN
        val ZONE: ZoneId = ZoneId.of("Europe/Berlin")
    }

    private val d = Libre3DemoData

    // Every minute of the 14 days before the anchor.
    private val minutes = (ANCHOR - Libre3DemoData.HISTORY_MS until ANCHOR step MIN).toList()

    @Test
    fun `glucose stays in range and is the same on every call`() {
        for (t in minutes) {
            val g = d.glucoseAt(t, ZONE)
            assertThat(g).isIn(Libre3DemoData.MIN_MGDL..Libre3DemoData.MAX_MGDL)
            assertThat(d.glucoseAt(t, ZONE)).isEqualTo(g)
        }
    }

    @Test
    fun `glucose is smooth from minute to minute`() {
        val steps = minutes.zipWithNext { a, b -> abs(d.glucoseAt(b, ZONE) - d.glucoseAt(a, ZONE)) }
        assertThat(steps.max()).isAtMost(5)
    }

    @Test
    fun `glucose has lows, highs and a daily swing`() {
        val all = minutes.map { d.glucoseAt(it, ZONE) }
        assertThat(all.min()).isLessThan(70)
        assertThat(all.max()).isGreaterThan(180)
        for (day in all.chunked(24 * 60)) {
            assertThat(day.max() - day.min()).isAtLeast(60)
        }
    }

    @Test
    fun `every arrow shows up in 14 days`() {
        val trends = minutes.map { d.trendAt(it, ZONE) }.toSet()
        assertThat(trends).containsExactly(
            Libre3Trend.FALLING_QUICKLY, Libre3Trend.FALLING, Libre3Trend.STABLE,
            Libre3Trend.RISING, Libre3Trend.RISING_QUICKLY,
        )
    }

    @Test
    fun `trend follows the demo rule over the rate`() {
        for (t in minutes) {
            val rate = d.rateAt(t, ZONE)
            val span = Libre3DemoData.TREND_SPAN_MINUTES
            val expected = (d.glucoseAt(t, ZONE) - d.glucoseAt(t - span * MIN, ZONE)) / span.toDouble()
            assertThat(rate).isWithin(1e-9).of(expected)
            val want = when {
                abs(rate) < Libre3DemoData.STABLE_BELOW -> Libre3Trend.STABLE
                rate >= Libre3DemoData.QUICK_FROM -> Libre3Trend.RISING_QUICKLY
                rate <= -Libre3DemoData.QUICK_FROM -> Libre3Trend.FALLING_QUICKLY
                rate > 0 -> Libre3Trend.RISING
                else -> Libre3Trend.FALLING
            }
            assertThat(d.trendAt(t, ZONE)).isEqualTo(want)
        }
    }

    @Test
    fun `the sensor at the anchor is three days old`() {
        val index = d.sensorIndex(ANCHOR, ANCHOR)
        assertThat(index).isEqualTo(0L)
        assertThat(d.sensor(ANCHOR, 0).activatedAtMs).isEqualTo(ANCHOR - Libre3DemoData.CURRENT_AGE_MS)
    }

    @Test
    fun `sensors run back to back with their own serials`() {
        val prev = d.sensor(ANCHOR, -1)
        val cur = d.sensor(ANCHOR, 0)
        val next = d.sensor(ANCHOR, 1)
        assertThat(cur.activatedAtMs - prev.activatedAtMs).isEqualTo(WEAR_MS)
        assertThat(next.activatedAtMs - cur.activatedAtMs).isEqualTo(WEAR_MS)
        assertThat(listOf(prev.serial, cur.serial, next.serial)).containsExactly("DEMO000999", "DEMO001000", "DEMO001001")
        assertThat(d.sensorIndex(ANCHOR, cur.activatedAtMs - 1)).isEqualTo(-1L)
        assertThat(d.sensorIndex(ANCHOR, next.activatedAtMs)).isEqualTo(1L)
        assertThat(d.sensorIndex(ANCHOR, next.activatedAtMs - 1)).isEqualTo(0L)
    }

    @Test
    fun `no reading in warm-up or after wear`() {
        val s = d.sensor(ANCHOR, 0)
        val warmupEnd = s.activatedAtMs + Libre3DemoData.WARMUP_MINUTES * MIN
        assertThat(d.reading(s, s.activatedAtMs, ZONE)).isNull()
        assertThat(d.reading(s, warmupEnd - 1, ZONE)).isNull()
        assertThat(d.reading(s, warmupEnd, ZONE)).isNotNull()
        assertThat(d.reading(s, s.activatedAtMs + WEAR_MS - 1, ZONE)).isNotNull()
        assertThat(d.reading(s, s.activatedAtMs + WEAR_MS, ZONE)).isNull()
    }

    @Test
    fun `a reading is usable and matches the curve`() {
        val s = d.sensor(ANCHOR, 0)
        val t = s.activatedAtMs + 1234 * MIN + 30_000
        val r = d.reading(s, t, ZONE)!!
        assertThat(r.lifeCount).isEqualTo(1234)
        assertThat(r.glucoseMgdl).isEqualTo(d.glucoseAt(t, ZONE))
        assertThat(r.uncappedGlucoseMgdl).isEqualTo(d.glucoseAt(t, ZONE))
        assertThat(r.rateOfChangeMgdlPerMinute).isEqualTo(d.rateAt(t, ZONE))
        assertThat(r.trend).isEqualTo(d.trendAt(t, ZONE))
        assertThat(r.sensorCondition).isEqualTo(Libre3SensorCondition.OK)
        assertThat(r.toSampleOrNull(s.activatedAtMs, Libre3DemoData.WEAR_MINUTES, Libre3DemoData.WARMUP_MINUTES))
            .isNotNull()
    }

    @Test
    fun `phase is ready at the anchor and warming after a sensor change`() {
        assertThat(d.warmupState(ANCHOR, ANCHOR).phase).isEqualTo(Libre3WarmupState.Phase.READY)
        val next = d.sensor(ANCHOR, 1)
        val state = d.warmupState(ANCHOR, next.activatedAtMs + 10 * MIN)
        assertThat(state.phase).isEqualTo(Libre3WarmupState.Phase.WARMING)
        assertThat(state.remainingMs).isEqualTo(50 * MIN)
        assertThat(state.endsAtEpochMs).isEqualTo(next.activatedAtMs + 60 * MIN)
        assertThat(d.warmupState(ANCHOR, next.activatedAtMs + 60 * MIN).phase)
            .isEqualTo(Libre3WarmupState.Phase.READY)
    }
}
