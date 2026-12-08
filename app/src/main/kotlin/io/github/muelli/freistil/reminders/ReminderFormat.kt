// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.reminders

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// Minutes in one day.
internal const val MINUTES_PER_DAY = 24 * 60

// Clock time of a reminder, as "HH:mm".
internal fun formatMinuteOfDay(minuteOfDay: Int, locale: Locale): String =
    LocalTime.of(minuteOfDay / 60, minuteOfDay % 60).format(DateTimeFormatter.ofPattern("HH:mm", locale))

// Moves a time by delta minutes. Wraps at midnight.
internal fun shiftMinuteOfDay(minuteOfDay: Int, delta: Int): Int =
    Math.floorMod(minuteOfDay + delta, MINUTES_PER_DAY)

// Short day names in Monday-first order.
internal fun shortDayName(day: DayOfWeek, locale: Locale): String =
    day.getDisplayName(TextStyle.SHORT, locale)

