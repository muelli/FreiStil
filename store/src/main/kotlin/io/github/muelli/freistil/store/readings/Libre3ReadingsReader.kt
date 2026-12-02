// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP12a, WP12h). The implementing worker does not change this file.
package io.github.muelli.freistil.store.readings

/** One stored reading that the screen can show: usable, with a glucose value. */
data class Libre3DisplayReading(
    val timestampMs: Long,
    val glucoseMgdl: Int,
    /** [io.github.muelli.freistil.protocol.parse.Libre3Trend.arrowName], or null for history rows. */
    val trendArrowName: String?,
)

/** What the screen reads from the store. Room stays inside this module. */
interface Libre3ReadingsReader {
    /** The newest usable reading with a glucose value, or null. */
    fun newest(): Libre3DisplayReading?

    /** Usable readings with a glucose value at or after [fromMs], oldest first. */
    fun since(fromMs: Long): List<Libre3DisplayReading>

    /** Usable readings with a glucose value from [fromMs] to [toMs], both included, oldest first (WP12h). */
    fun between(fromMs: Long, toMs: Long): List<Libre3DisplayReading>

    /** The time of the oldest usable reading with a glucose value, or null (WP12h). */
    fun oldestTimestampMs(): Long?
}
