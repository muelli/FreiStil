// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import io.github.muelli.freistil.store.notes.Libre3NoteDao
import io.github.muelli.freistil.store.notes.Libre3NoteEntity
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import io.github.muelli.freistil.store.reminders.Libre3ReminderDao
import io.github.muelli.freistil.store.reminders.Libre3ReminderEntity

@Database(
    entities = [Libre3ReadingEntity::class, Libre3NoteEntity::class, Libre3ReminderEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
@TypeConverters(Libre3ReadingConverters::class, Libre3NoteConverters::class)
abstract class Libre3ReadingsDatabase : RoomDatabase() {
    abstract fun readings(): Libre3ReadingDao

    abstract fun notes(): Libre3NoteDao

    abstract fun reminders(): Libre3ReminderDao
}

/** Stores the source by name. */
class Libre3ReadingConverters {
    @TypeConverter
    fun fromSource(source: Libre3ReadingSource): String = source.name

    @TypeConverter
    fun toSource(name: String): Libre3ReadingSource = Libre3ReadingSource.valueOf(name)
}

/** Stores the note kind by name. */
class Libre3NoteConverters {
    @TypeConverter
    fun fromKind(kind: Libre3NoteKind): String = kind.name

    @TypeConverter
    fun toKind(name: String): Libre3NoteKind = Libre3NoteKind.valueOf(name)
}
