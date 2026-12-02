// SPDX-License-Identifier: AGPL-3.0-or-later
// Maps stored rows to Health Connect records. One record per sensor minute.
package io.github.muelli.freistil.health

import io.github.muelli.freistil.store.readings.Libre3ReadingSource
import io.github.muelli.freistil.store.readings.Libre3StoredReading
import java.time.Instant
import java.time.ZoneId

object Libre3HealthRecordMapper {

    // The ID has no source. Every source of one minute shares it.
    fun clientRecordId(serial: String, lifeCount: Int): String = "freistil-$serial-$lifeCount"

    // Null for a row that is not usable or has no value.
    fun map(row: Libre3StoredReading, zone: ZoneId): Libre3HealthRecord? {
        val mgdl = row.glucoseMgdl
        if (!row.usable || mgdl == null) return null
        return Libre3HealthRecord(
            clientRecordId = clientRecordId(row.serial, row.lifeCount),
            version = Libre3ReadingSource.valueOf(row.source).rank.toLong(),
            timeMs = row.timestampMs,
            zoneOffsetSeconds = zone.rules.getOffset(Instant.ofEpochMilli(row.timestampMs)).totalSeconds,
            glucoseMgdl = mgdl.toDouble(),
        )
    }
}
