// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP25a). The worker fills in the bodies and keeps the signatures.
// Demo flavour only (D73): made-up values, never given to another app.
package io.github.muelli.freistil.demo

import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.parse.Libre3SensorCondition
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.protocol.warmup.Libre3WarmupClock
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/** One made-up sensor. Index 0 is the sensor that runs at the anchor. */
data class Libre3DemoSensor(val index: Long, val serial: String, val activatedAtMs: Long)

/**
 * Made-up sensors and glucose. Every value is a function of time only.
 *
 * The anchor is the first start of the demo app. Sensors run back to back, without a gap.
 */
object Libre3DemoData {
    // Libre 3 Plus life, as in the NFC fixture protocol/src/test/.../nfc/Libre3NfcCommandsTest.kt:93.
    const val WEAR_MINUTES = 21600
    const val WARMUP_MINUTES = Libre3WarmupClock.DEFAULT_WARMUP_MINUTES

    // Demo choices, not sensor values.
    const val HISTORY_MS = 14L * 24 * 60 * 60_000
    const val CURRENT_AGE_MS = 3L * 24 * 60 * 60_000
    const val MIN_MGDL = 40
    const val MAX_MGDL = 350
    const val SERIAL_PREFIX = "DEMO"

    // Demo trend rule over [TREND_SPAN_MINUTES], not the sensor's own rule.
    const val TREND_SPAN_MINUTES = 5
    const val STABLE_BELOW = 1.0
    const val QUICK_FROM = 2.0

    private const val WEAR_MS = WEAR_MINUTES * 60_000L

    // Shape of the curve. Meals are narrow peaks so that the arrows reach quick rises.
    private val MEAL_HOURS = doubleArrayOf(7.5, 12.5, 19.0)
    private val MEAL_PEAKS = doubleArrayOf(60.0, 55.0, 75.0)
    private const val MEAL_SIGMA_HOURS = 0.35
    private const val NIGHT_LOW_HOUR = 3.0
    private const val NIGHT_LOW_SIGMA_HOURS = 0.6

    // Fixed integer hash of a day and a salt. Same unit value on every run.
    private fun dayUnit(day: Long, salt: Int): Double {
        var x = (day xor salt.toLong()).toInt() * -0x61c88647
        x = x xor (x ushr 15)
        x *= 0x2c1b3c6d
        x = x xor (x ushr 12)
        x *= 0x297a2d39
        x = x xor (x ushr 15)
        return (x ushr 8) / 16_777_216.0
    }

    // Baseline of one day, 80 to 130 mg/dL.
    private fun dayBaseline(day: Long): Double = 80.0 + 50.0 * dayUnit(day, 1)

    // Peak height of one meal on one day, scaled by 0.85 to 1.15.
    private fun mealPeak(day: Long, meal: Int): Double =
        MEAL_PEAKS[meal] * (0.85 + 0.3 * dayUnit(day, 10 + meal))

    // Some nights hold a low of 25 to 40 mg/dL around 03:00.
    private fun nightLow(day: Long): Double =
        if (dayUnit(day, 3) < 0.4) 25.0 + 15.0 * dayUnit(day, 4) else 0.0

    /** Index of the sensor that runs at [timeMs]. Floor division, so times before the anchor give -1, -2 and so on. */
    fun sensorIndex(anchorMs: Long, timeMs: Long): Long =
        Math.floorDiv(timeMs - (anchorMs - CURRENT_AGE_MS), WEAR_MS)

    /** Sensor [index]. It starts at anchorMs - CURRENT_AGE_MS + index * WEAR_MS. Serial: prefix, then index + 1000, six digits. */
    fun sensor(anchorMs: Long, index: Long): Libre3DemoSensor = Libre3DemoSensor(
        index = index,
        serial = SERIAL_PREFIX + (index + 1000).toString().padStart(6, '0'),
        activatedAtMs = anchorMs - CURRENT_AGE_MS + index * WEAR_MS,
    )

    /** Glucose in mg/dL at the minute of [timeMs], in MIN_MGDL..MAX_MGDL. Meals follow the local clock of [zone]. */
    fun glucoseAt(timeMs: Long, zone: ZoneId): Int {
        // Whole minutes only, so every second of a minute gives one value.
        val local = Instant.ofEpochMilli(Math.floorDiv(timeMs, 60_000L) * 60_000L).atZone(zone)
        val day = local.toLocalDate().toEpochDay()
        val hour = local.hour + local.minute / 60.0
        // Blend between two daily baselines, so that midnight does not jump.
        val f = hour / 24.0
        val blend = f * f * (3 - 2 * f)
        var mgdl = dayBaseline(day) + (dayBaseline(day + 1) - dayBaseline(day)) * blend
        for (meal in MEAL_HOURS.indices) {
            val x = (hour - MEAL_HOURS[meal]) / MEAL_SIGMA_HOURS
            mgdl += mealPeak(day, meal) * exp(-0.5 * x * x)
        }
        val n = (hour - NIGHT_LOW_HOUR) / NIGHT_LOW_SIGMA_HOURS
        mgdl -= nightLow(day) * exp(-0.5 * n * n)
        return mgdl.coerceIn(MIN_MGDL.toDouble(), MAX_MGDL.toDouble()).roundToInt()
    }

    /** (glucoseAt(t) - glucoseAt(t - TREND_SPAN_MINUTES)) / TREND_SPAN_MINUTES, in mg/dL per minute. */
    fun rateAt(timeMs: Long, zone: ZoneId): Double =
        (glucoseAt(timeMs, zone) - glucoseAt(timeMs - TREND_SPAN_MINUTES * 60_000L, zone)).toDouble() /
            TREND_SPAN_MINUTES

    /** STABLE below STABLE_BELOW, QUICKLY from QUICK_FROM, else RISING or FALLING. Uses rateAt. */
    fun trendAt(timeMs: Long, zone: ZoneId): Libre3Trend {
        val rate = rateAt(timeMs, zone)
        return when {
            abs(rate) < STABLE_BELOW -> Libre3Trend.STABLE
            rate >= QUICK_FROM -> Libre3Trend.RISING_QUICKLY
            rate <= -QUICK_FROM -> Libre3Trend.FALLING_QUICKLY
            rate > 0 -> Libre3Trend.RISING
            else -> Libre3Trend.FALLING
        }
    }

    /**
     * The reading of [sensor] at the minute of [timeMs], or null in warm-up or after the end of wear.
     *
     * Life count is whole minutes since activation. The reading is usable: condition OK, good, actionable.
     */
    fun reading(sensor: Libre3DemoSensor, timeMs: Long, zone: ZoneId): Libre3GlucoseReading? {
        val lifeCount = Math.floorDiv(timeMs - sensor.activatedAtMs, 60_000L)
        if (lifeCount < WARMUP_MINUTES || lifeCount >= WEAR_MINUTES) return null
        val glucose = glucoseAt(timeMs, zone)
        return Libre3GlucoseReading(
            lifeCount = lifeCount.toInt(),
            glucoseMgdl = glucose,
            uncappedGlucoseMgdl = glucose,
            rateOfChangeMgdlPerMinute = rateAt(timeMs, zone),
            trend = trendAt(timeMs, zone),
            sensorCondition = Libre3SensorCondition.OK,
            dataQualityGood = true,
            actionable = true,
            trendAndStatusByte = 0,
        )
    }

    /** The phase for the screen at [nowMs]: WARMING with remainingMs and endsAtEpochMs, else READY. */
    fun warmupState(anchorMs: Long, nowMs: Long): Libre3WarmupState {
        val sensor = sensor(anchorMs, sensorIndex(anchorMs, nowMs))
        val endMs = sensor.activatedAtMs + WARMUP_MINUTES * 60_000L
        return if (nowMs < endMs) {
            Libre3WarmupState(
                phase = Libre3WarmupState.Phase.WARMING,
                remainingMs = endMs - nowMs,
                endsAtEpochMs = endMs,
            )
        } else {
            Libre3WarmupState(phase = Libre3WarmupState.Phase.READY)
        }
    }
}
