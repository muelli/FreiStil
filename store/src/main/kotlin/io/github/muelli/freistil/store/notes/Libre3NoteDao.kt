// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.notes

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface Libre3NoteDao {
    @Insert
    fun insert(entity: Libre3NoteEntity): Long

    @Update
    fun update(entity: Libre3NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    fun delete(id: Long)

    @Query("SELECT * FROM notes ORDER BY timestampMs DESC")
    fun all(): List<Libre3NoteEntity>

    @Query("SELECT * FROM notes WHERE timestampMs BETWEEN :fromMs AND :toMs ORDER BY timestampMs")
    fun between(fromMs: Long, toMs: Long): List<Libre3NoteEntity>
}
