// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalSample
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.parse.toSampleOrNull
import io.github.muelli.freistil.protocol.warmup.Libre3WarmupClock

/** Turns protocol readings into rows. Returns true when a row was stored. Nothing is stored without an activation time. */
class Libre3ReadingRepository(private val dao: Libre3ReadingDao) {

    fun addRealtime(
        serial: String,
        activatedAtMs: Long,
        wearMinutes: Int?,
        warmupMinutes: Int,
        reading: Libre3GlucoseReading,
    ): Boolean {
        if (activatedAtMs <= 0L) return false
        val entity = Libre3ReadingEntity(
            serial = serial,
            lifeCount = reading.lifeCount,
            timestampMs = Libre3WarmupClock.sampleTimeMs(activatedAtMs, reading.lifeCount),
            glucoseMgdl = reading.glucoseMgdl,
            rawValue = reading.uncappedGlucoseMgdl,
            source = Libre3ReadingSource.REALTIME,
            trend = reading.trend.arrowName,
            rateOfChangeMgdlPerMin = reading.rateOfChangeMgdlPerMinute,
            usable = reading.toSampleOrNull(activatedAtMs, wearMinutes, warmupMinutes) != null,
        )
        return dao.storeIfHigherRank(entity)
    }

    fun addClinical(
        serial: String,
        activatedAtMs: Long,
        wearMinutes: Int?,
        warmupMinutes: Int,
        record: Libre3ClinicalRecord,
    ): Boolean {
        if (activatedAtMs <= 0L) return false
        val clock = Libre3WarmupClock(record.lifeCount, warmupMinutes, wearMinutes)
        val entity = Libre3ReadingEntity(
            serial = serial,
            lifeCount = record.lifeCount,
            timestampMs = Libre3WarmupClock.sampleTimeMs(activatedAtMs, record.lifeCount),
            glucoseMgdl = record.currentGlucoseMgdl,
            rawValue = record.currentGlucoseRaw,
            source = Libre3ReadingSource.CLINICAL,
            trend = null,
            rateOfChangeMgdlPerMin = null,
            usable = record.currentGlucoseMgdl != null && !clock.isWarmingUp && !clock.isExpired,
        )
        return dao.storeIfHigherRank(entity)
    }

    fun addHistorical(
        serial: String,
        activatedAtMs: Long,
        wearMinutes: Int?,
        warmupMinutes: Int,
        sample: Libre3HistoricalSample,
    ): Boolean {
        if (activatedAtMs <= 0L) return false
        val clock = Libre3WarmupClock(sample.lifeCount, warmupMinutes, wearMinutes)
        val entity = Libre3ReadingEntity(
            serial = serial,
            lifeCount = sample.lifeCount,
            timestampMs = Libre3WarmupClock.sampleTimeMs(activatedAtMs, sample.lifeCount),
            glucoseMgdl = sample.glucoseMgdl,
            rawValue = sample.rawValue,
            source = Libre3ReadingSource.HISTORICAL,
            trend = null,
            rateOfChangeMgdlPerMin = null,
            usable = sample.glucoseMgdl != null && !clock.isWarmingUp && !clock.isExpired,
        )
        return dao.storeIfHigherRank(entity)
    }
}
