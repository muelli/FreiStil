// SPDX-License-Identifier: AGPL-3.0-or-later
// Shared by the home screen and the widget, so both show the same five arrows.
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.parse.Libre3Trend

object Libre3TrendGlyph {

    /** The arrow and its spoken name, or null when the trend has no arrow. */
    fun of(trend: Libre3Trend): Pair<String, Int>? = when (trend) {
        Libre3Trend.FALLING_QUICKLY -> "↓" to R.string.trend_falling_quickly
        Libre3Trend.FALLING -> "↘" to R.string.trend_falling
        Libre3Trend.STABLE -> "→" to R.string.trend_stable
        Libre3Trend.RISING -> "↗" to R.string.trend_rising
        Libre3Trend.RISING_QUICKLY -> "↑" to R.string.trend_rising_quickly
        Libre3Trend.NOT_DETERMINED, Libre3Trend.UNKNOWN -> null
    }
}
