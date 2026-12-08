// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.reminders

import androidx.compose.runtime.saveable.Saver
import io.github.muelli.freistil.store.reminders.Libre3Reminder
import java.time.DayOfWeek

// Keeps the opened reminder across a rotation. Null means new.
internal val Libre3ReminderStateSaver = Saver<Libre3Reminder?, Any>(
    save = { reminder -> reminder?.let { reminderToList(it) } ?: emptyList<Any>() },
    restore = { saved -> (saved as List<*>).takeIf { it.isNotEmpty() }?.let { reminderFromList(it) } },
)

// Keeps the draft in the editor across a rotation.
internal val Libre3ReminderDraftSaver = Saver<Libre3Reminder, Any>(
    save = { reminder -> reminderToList(reminder) },
    restore = { saved -> reminderFromList(saved as List<*>) },
)

private fun reminderToList(reminder: Libre3Reminder): List<Any> = listOf(
    reminder.id,
    reminder.label,
    reminder.minuteOfDay,
    reminder.days.map { it.name },
    reminder.enabled,
)

private fun reminderFromList(parts: List<*>): Libre3Reminder = Libre3Reminder(
    id = parts[0] as Long,
    label = parts[1] as String,
    minuteOfDay = parts[2] as Int,
    days = (parts[3] as List<*>).map { DayOfWeek.valueOf(it as String) }.toSet(),
    enabled = parts[4] as Boolean,
)
