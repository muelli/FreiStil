// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.reminders

/** Keeps the reminders of the user on the device. */
interface Libre3RemindersStore {
    /** Stores a new reminder. The id of [reminder] is ignored. Returns the new id. */
    fun add(reminder: Libre3Reminder): Long

    /** Replaces the reminder with the id of [reminder]. */
    fun update(reminder: Libre3Reminder)

    fun delete(id: Long)

    /** Returns the reminder with [id], or null when there is none. */
    fun get(id: Long): Libre3Reminder?

    /** All reminders, sorted by time of day, then by id. */
    fun all(): List<Libre3Reminder>
}
