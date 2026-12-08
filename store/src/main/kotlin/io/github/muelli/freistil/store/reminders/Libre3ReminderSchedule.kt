// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.reminders

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Computes when a reminder fires next. Times are local to the given zone. */
object Libre3ReminderSchedule {
    const val MAX_LABEL = 60

    private const val MINUTES_PER_DAY = 24 * 60

    // Seven dates cover every weekday. The eighth date covers a time that has passed today.
    private const val MAX_DATES = 8

    fun isValid(r: Libre3Reminder): Boolean =
        r.minuteOfDay in 0 until MINUTES_PER_DAY && r.label.length <= MAX_LABEL

    /** Returns the next fire time in epoch milliseconds, or null when the reminder is disabled. */
    fun nextFireMs(r: Libre3Reminder, nowMs: Long, zone: ZoneId): Long? {
        require(isValid(r))
        if (!r.enabled) return null
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val time = LocalTime.of(r.minuteOfDay / 60, r.minuteOfDay % 60)
        for (offset in 0 until MAX_DATES) {
            val date = today.plusDays(offset.toLong())
            // An empty set of days fires on any date.
            if (r.days.isNotEmpty() && date.dayOfWeek !in r.days) continue
            // ZonedDateTime.of moves a skipped time forward.
            // It takes the earlier offset for a repeated time.
            val fireMs = ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()
            if (fireMs > nowMs) return fireMs
        }
        return null
    }
}
