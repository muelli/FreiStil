// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.notes

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Room row of a note. Stays inside this module. */
@Entity(tableName = "notes", indices = [Index("timestampMs")])
data class Libre3NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val timestampMs: Long,
    val kind: Libre3NoteKind,
    val amount: Double?,
    val text: String,
)
