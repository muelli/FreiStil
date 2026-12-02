// SPDX-License-Identifier: AGPL-3.0-or-later
// Lead contract for WP16 (D21): every stored row, for the CSV export. Room stays inside :store.
package io.github.muelli.freistil.store.readings

/** One stored row as the export sees it. [source] is the name of [Libre3ReadingSource]. */
data class Libre3StoredReading(
    val serial: String,
    val lifeCount: Int,
    val timestampMs: Long,
    val glucoseMgdl: Int?,
    val rawValue: Int,
    val source: String,
    val trend: String?,
    val rateOfChangeMgdlPerMin: Double?,
    val usable: Boolean,
)

/** Gives every stored row, oldest first. Rows that are not usable are included. */
interface Libre3ReadingsExportSource {
    fun all(): List<Libre3StoredReading>
}
