// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.reminders

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Room row of a reminder. Stays inside this module. */
@Entity(tableName = "reminders")
data class Libre3ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val label: String,
    val minuteOfDay: Int,
    // Bit n is set when the day has DayOfWeek.value n + 1. Monday is bit 0.
    val days: Int,
    val enabled: Boolean,
)
