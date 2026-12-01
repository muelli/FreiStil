// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

@Database(entities = [Libre3ReadingEntity::class], version = 1, exportSchema = true)
@TypeConverters(Libre3ReadingConverters::class)
abstract class Libre3ReadingsDatabase : RoomDatabase() {
    abstract fun readings(): Libre3ReadingDao
}

/** Stores the source by name. */
class Libre3ReadingConverters {
    @TypeConverter
    fun fromSource(source: Libre3ReadingSource): String = source.name

    @TypeConverter
    fun toSource(name: String): Libre3ReadingSource = Libre3ReadingSource.valueOf(name)
}
