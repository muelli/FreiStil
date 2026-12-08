// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.notes

/** Keeps the notes of the user on the device. */
interface Libre3NotesStore {
    /** Stores a new note. The id of [note] is ignored. Returns the new id. */
    fun add(note: Libre3Note): Long

    /** Replaces the note with the id of [note]. */
    fun update(note: Libre3Note)

    fun delete(id: Long)

    /** All notes, newest first. */
    fun all(): List<Libre3Note>

    /** Notes from [fromMs] to [toMs], both included, oldest first. */
    fun between(fromMs: Long, toMs: Long): List<Libre3Note>
}
