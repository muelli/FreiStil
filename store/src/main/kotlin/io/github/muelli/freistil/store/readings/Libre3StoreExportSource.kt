// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

/** Gives the stored rows for the export and the mirror. */
class Libre3StoreExportSource(private val dao: Libre3ReadingDao) :
    Libre3ReadingsExportSource,
    Libre3ReadingsMirrorSource {

    // The DAO orders the rows oldest first. Unusable rows are kept on purpose.
    override fun all(): List<Libre3StoredReading> = dao.all().map { toStored(it) }

    override fun find(serial: String, lifeCount: Int): Libre3StoredReading? =
        dao.find(serial, lifeCount)?.let { toStored(it) }

    // The DAO orders the rows oldest first.
    override fun allUsable(): List<Libre3StoredReading> = dao.allUsable().map { toStored(it) }

    private fun toStored(entity: Libre3ReadingEntity): Libre3StoredReading = Libre3StoredReading(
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
