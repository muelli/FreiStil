// SPDX-License-Identifier: AGPL-3.0-or-later
// Plans one exact wake-up for each reminder (D111). The controller uses it and tests replace it.
package io.github.muelli.freistil.reminders

interface Libre3ReminderAlarms {
    /** Plans the wake-up of reminder [id] at [atMs]. A new plan replaces the old one. */
    fun set(id: Long, atMs: Long)

    /** Cancels the wake-up of reminder [id]. Does nothing when there is none. */
    fun cancel(id: Long)
}
