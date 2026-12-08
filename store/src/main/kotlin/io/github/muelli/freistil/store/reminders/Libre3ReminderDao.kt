// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.reminders

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface Libre3ReminderDao {
    @Insert
    fun insert(entity: Libre3ReminderEntity): Long

    @Update
    fun update(entity: Libre3ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    fun delete(id: Long)

    @Query("SELECT * FROM reminders WHERE id = :id")
    fun get(id: Long): Libre3ReminderEntity?

    @Query("SELECT * FROM reminders ORDER BY minuteOfDay, id")
    fun all(): List<Libre3ReminderEntity>
}
