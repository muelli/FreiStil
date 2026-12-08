// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.notes

import androidx.compose.runtime.saveable.Saver
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.notes.Libre3NoteKind

// Keeps the note in the editor across a rotation.
internal val Libre3NoteStateSaver = Saver<Libre3Note?, Any>(
    save = { note -> noteToList(note) },
    restore = { saved -> noteFromList(saved as List<*>) },
)

private fun noteToList(note: Libre3Note?): List<Any?> =
    if (note == null) {
        emptyList()
    } else {
        listOf(note.id, note.timestampMs, note.kind.name, note.amount, note.text)
    }

private fun noteFromList(parts: List<*>): Libre3Note? =
    if (parts.isEmpty()) {
        null
    } else {
        Libre3Note(
            id = parts[0] as Long,
            timestampMs = parts[1] as Long,
            kind = Libre3NoteKind.valueOf(parts[2] as String),
            amount = parts[3] as Double?,
            text = parts[4] as String,
        )
    }
