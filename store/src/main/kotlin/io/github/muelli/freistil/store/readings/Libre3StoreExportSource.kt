// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

/** Gives every stored row for the export. Room stays behind this class. */
class Libre3StoreExportSource(private val dao: Libre3ReadingDao) : Libre3ReadingsExportSource {

    // The DAO orders the rows oldest first. Unusable rows are kept on purpose.
    override fun all(): List<Libre3StoredReading> = dao.all().map { entity ->
        Libre3StoredReading(
            serial = entity.serial,
            lifeCount = entity.lifeCount,
            timestampMs = entity.timestampMs,
            glucoseMgdl = entity.glucoseMgdl,
            rawValue = entity.rawValue,
            source = entity.source.name,
            trend = entity.trend,
            rateOfChangeMgdlPerMin = entity.rateOfChangeMgdlPerMin,
            usable = entity.usable,
        )
    }
}
