// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP25a). The worker fills in the bodies and keeps the signatures.
// Demo flavour only (D73): made-up values, never given to another app.
package io.github.muelli.freistil.demo

import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.protocol.warmup.Libre3WarmupClock
import java.time.ZoneId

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

    /** Index of the sensor that runs at [timeMs]. Floor division, so times before the anchor give -1, -2 and so on. */
    fun sensorIndex(anchorMs: Long, timeMs: Long): Long = TODO()

    /** Sensor [index]. It starts at anchorMs - CURRENT_AGE_MS + index * WEAR_MS. Serial: prefix, then index + 1000, six digits. */
    fun sensor(anchorMs: Long, index: Long): Libre3DemoSensor = TODO()

    /** Glucose in mg/dL at the minute of [timeMs], in MIN_MGDL..MAX_MGDL. Meals follow the local clock of [zone]. */
    fun glucoseAt(timeMs: Long, zone: ZoneId): Int = TODO()

    /** (glucoseAt(t) - glucoseAt(t - TREND_SPAN_MINUTES)) / TREND_SPAN_MINUTES, in mg/dL per minute. */
    fun rateAt(timeMs: Long, zone: ZoneId): Double = TODO()

    /** STABLE below STABLE_BELOW, QUICKLY from QUICK_FROM, else RISING or FALLING. Uses rateAt. */
    fun trendAt(timeMs: Long, zone: ZoneId): Libre3Trend = TODO()

    /**
     * The reading of [sensor] at the minute of [timeMs], or null in warm-up or after the end of wear.
     *
     * Life count is whole minutes since activation. The reading is usable: condition OK, good, actionable.
     */
    fun reading(sensor: Libre3DemoSensor, timeMs: Long, zone: ZoneId): Libre3GlucoseReading? = TODO()

    /** The phase for the screen at [nowMs]: WARMING with remainingMs and endsAtEpochMs, else READY. */
    fun warmupState(anchorMs: Long, nowMs: Long): Libre3WarmupState = TODO()
}
