// SPDX-License-Identifier: AGPL-3.0-or-later
// Turns the home state into the widget content. The app rules decide the value and arrow.
package io.github.muelli.freistil.widget

import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3HomeStateMapper
import io.github.muelli.freistil.ui.Libre3HomeUi
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** What the widget shows. [Libre3WidgetViews] draws it. */
data class Libre3WidgetUi(
    val hasSensor: Boolean,
    val value: String?,
    val unit: String,
    val trend: Libre3Trend?,
    val timeText: String?,
)

object Libre3WidgetMapper {

    fun map(home: Libre3HomeUi, newestMs: Long?, nowMs: Long, locale: Locale, zone: TimeZone): Libre3WidgetUi =
        Libre3WidgetUi(
            hasSensor = home.hasSensor,
            value = home.value,
            unit = Libre3GlucoseFormat.label(home.unit),
            trend = home.trend,
            timeText = timeText(home.hasSensor, newestMs, nowMs, locale, zone),
        )

    /** The time when the value must hide, or null when no redraw is needed. */
    fun hideAtMs(newestMs: Long?, nowMs: Long): Long? {
        if (newestMs == null) return null
        // A redraw at this time hides the value that is now too old.
        val hideAt = newestMs + Libre3HomeStateMapper.STALE_AFTER_MS
        return hideAt.takeIf { it > nowMs }
    }

    private fun timeText(hasSensor: Boolean, newestMs: Long?, nowMs: Long, locale: Locale, zone: TimeZone): String? {
        if (!hasSensor || newestMs == null) return null
        // The date is shown only for a reading from another day.
        val pattern = if (sameDay(newestMs, nowMs, zone)) "HH:mm" else "MMM d HH:mm"
        return SimpleDateFormat(pattern, locale).apply { timeZone = zone }.format(Date(newestMs))
    }

    private fun sameDay(aMs: Long, bMs: Long, zone: TimeZone): Boolean {
        val a = Calendar.getInstance(zone).apply { timeInMillis = aMs }
        val b = Calendar.getInstance(zone).apply { timeInMillis = bMs }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
