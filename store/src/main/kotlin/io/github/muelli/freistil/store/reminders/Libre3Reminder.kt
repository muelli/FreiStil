// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.reminders

import java.time.DayOfWeek

/**
 * A reminder at a local time of day. An empty [days] set means the reminder fires once.
 * An id of 0 means the reminder is not stored yet.
 */
data class Libre3Reminder(
    val id: Long,
    val label: String,
    val minuteOfDay: Int,
    val days: Set<DayOfWeek>,
    val enabled: Boolean,
)
