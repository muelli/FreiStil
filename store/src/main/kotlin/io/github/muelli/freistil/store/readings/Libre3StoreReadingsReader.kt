// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

/** Reads the screen view of the readings. Room stays behind this class. */
class Libre3StoreReadingsReader(private val dao: Libre3ReadingDao) : Libre3ReadingsReader {

    override fun newest(): Libre3DisplayReading? = dao.newestUsable()?.toDisplay()

    override fun since(fromMs: Long): List<Libre3DisplayReading> =
        dao.usableSince(fromMs).map { it.toDisplay() }

    override fun between(fromMs: Long, toMs: Long): List<Libre3DisplayReading> =
        dao.usableBetween(fromMs, toMs).map { it.toDisplay() }

    override fun oldestTimestampMs(): Long? = dao.oldestUsableTimestamp()

    // The DAO only returns rows with a glucose value.
    private fun Libre3ReadingEntity.toDisplay() =
        Libre3DisplayReading(timestampMs, glucoseMgdl!!, trend)
}
