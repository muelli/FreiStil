// SPDX-License-Identifier: AGPL-3.0-or-later
// Lead contract for WP19a (D57): the mirror talks to Health Connect only through these types.
// Host tests give fakes. The real client wraps connect-client 1.1.0.
package io.github.muelli.freistil.health

/** One glucose record as the mirror writes it. */
data class Libre3HealthRecord(
    val clientRecordId: String,
    val version: Long,
    val timeMs: Long,
    val zoneOffsetSeconds: Int,
    val glucoseMgdl: Double,
)

/** Blocking calls. Each one throws when Health Connect refuses or fails. */
interface Libre3HealthClient {
    /** True when Health Connect is installed and the write permission is granted. */
    fun canWrite(): Boolean

    /** Inserts or replaces by client record ID. The higher version wins. */
    fun upsert(records: List<Libre3HealthRecord>)

    /** Deletes this app's records with these client record IDs. Unknown IDs are no error. */
    fun delete(clientRecordIds: List<String>)
}

/** What the user chose, and whether a full sync is due. */
interface Libre3HealthSettings {
    var enabled: Boolean
    var needsFullSync: Boolean
}
