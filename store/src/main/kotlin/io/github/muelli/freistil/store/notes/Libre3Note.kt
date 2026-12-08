// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.notes

/** A note on the device. An id of 0 means the note is not stored yet. */
data class Libre3Note(
    val id: Long,
    val timestampMs: Long,
    val kind: Libre3NoteKind,
    val amount: Double?,
    val text: String,
)
