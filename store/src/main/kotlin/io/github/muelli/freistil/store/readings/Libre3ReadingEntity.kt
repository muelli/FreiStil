// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

import androidx.room.Entity
import androidx.room.Index

/** Where a reading came from. A higher rank wins for the same sensor minute. */
enum class Libre3ReadingSource(val rank: Int) { HISTORICAL(1), CLINICAL(2), REALTIME(3) }

@Entity(tableName = "readings", primaryKeys = ["serial", "lifeCount"], indices = [Index("timestampMs")])
data class Libre3ReadingEntity(
    val serial: String,
    val lifeCount: Int,
    val timestampMs: Long,
    val glucoseMgdl: Int?,
    val rawValue: Int,
    val source: Libre3ReadingSource,
    val trend: String?,
    val rateOfChangeMgdlPerMin: Double?,
    val usable: Boolean,
)
