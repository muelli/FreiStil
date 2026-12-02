// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class Libre3ReadingDao {
    @Query("SELECT * FROM readings WHERE serial = :serial AND lifeCount = :lifeCount")
    abstract fun find(serial: String, lifeCount: Int): Libre3ReadingEntity?

    @Query("SELECT * FROM readings WHERE timestampMs BETWEEN :fromMs AND :toMs ORDER BY timestampMs")
    abstract fun between(fromMs: Long, toMs: Long): List<Libre3ReadingEntity>

    @Query("SELECT * FROM readings ORDER BY timestampMs")
    abstract fun all(): List<Libre3ReadingEntity>

    @Query("SELECT COUNT(*) FROM readings")
    abstract fun count(): Int

    @Query("SELECT MAX(lifeCount) FROM readings WHERE serial = :serial")
    abstract fun newestLifeCount(serial: String): Int?

    @Query("SELECT * FROM readings WHERE usable = 1 AND glucoseMgdl IS NOT NULL ORDER BY timestampMs DESC LIMIT 1")
    abstract fun newestUsable(): Libre3ReadingEntity?

    @Query("SELECT * FROM readings WHERE usable = 1 AND glucoseMgdl IS NOT NULL ORDER BY timestampMs")
    abstract fun allUsable(): List<Libre3ReadingEntity>

    @Query("SELECT * FROM readings WHERE usable = 1 AND glucoseMgdl IS NOT NULL AND timestampMs >= :fromMs ORDER BY timestampMs")
    abstract fun usableSince(fromMs: Long): List<Libre3ReadingEntity>

    @Query("SELECT * FROM readings WHERE usable = 1 AND glucoseMgdl IS NOT NULL AND timestampMs BETWEEN :fromMs AND :toMs ORDER BY timestampMs")
    abstract fun usableBetween(fromMs: Long, toMs: Long): List<Libre3ReadingEntity>

    @Query("SELECT MIN(timestampMs) FROM readings WHERE usable = 1 AND glucoseMgdl IS NOT NULL")
    abstract fun oldestUsableTimestamp(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract fun replace(entity: Libre3ReadingEntity)

    /** Stores [entity] unless a row of the same or a higher rank exists for that minute. True when stored. */
    @Transaction
    open fun storeIfHigherRank(entity: Libre3ReadingEntity): Boolean {
        val existing = find(entity.serial, entity.lifeCount)
        if (existing != null && existing.source.rank >= entity.source.rank) return false
        replace(entity)
        return true
    }
}
