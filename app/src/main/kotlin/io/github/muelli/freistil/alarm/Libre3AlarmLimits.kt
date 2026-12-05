// SPDX-License-Identifier: AGPL-3.0-or-later
// Alarm limits of D79 (human decision).
package io.github.muelli.freistil.alarm

import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.math.BigDecimal
import java.math.RoundingMode

object Libre3AlarmLimits {
    val URGENT_LOW_RANGE = 40..70
    val LOW_RANGE = 55..120
    val HIGH_RANGE = 120..400
    val SIGNAL_LOSS_RANGE = 10..60

    // Only ASCII digits, one optional decimal with one digit.
    private val MMOL_TEXT = Regex("[0-9]+([.,][0-9])?")

    // The order holds whatever the switches are. A disabled alarm keeps its limit.
    fun isValid(config: Libre3AlarmConfig): Boolean =
        config.urgentLowMgdl in URGENT_LOW_RANGE &&
            config.lowMgdl in LOW_RANGE &&
            config.highMgdl in HIGH_RANGE &&
            config.signalLossMinutes in SIGNAL_LOSS_RANGE &&
            config.urgentLowMgdl < config.lowMgdl &&
            config.lowMgdl < config.highMgdl

    /** Reads a limit typed in [unit]. Returns null for text that is not a number. Ranges are not checked. */
    fun parseMgdl(text: String, unit: Libre3GlucoseUnit): Int? {
        val trimmed = text.trim()
        return when (unit) {
            Libre3GlucoseUnit.MGDL ->
                if (trimmed.all { it in '0'..'9' }) trimmed.toIntOrNull() else null
            Libre3GlucoseUnit.MMOL -> {
                if (!MMOL_TEXT.matches(trimmed)) return null
                // The factor is the same one the display uses. Half up matches the display.
                val mgdl = BigDecimal(trimmed.replace(',', '.'))
                    .multiply(BigDecimal(Libre3GlucoseFormat.MMOLL_TO_MGDL.toString()))
                    .setScale(0, RoundingMode.HALF_UP)
                runCatching { mgdl.intValueExact() }.getOrNull()
            }
        }
    }
}
