// SPDX-License-Identifier: AGPL-3.0-or-later
// Lead contract for WP19a (D57): stored rows for the Health Connect mirror. Room stays inside :store.
package io.github.muelli.freistil.store.readings

interface Libre3ReadingsMirrorSource {
    /** The stored row of one sensor minute, or null. */
    fun find(serial: String, lifeCount: Int): Libre3StoredReading?

    /** Every usable row with a value, oldest first. */
    fun allUsable(): List<Libre3StoredReading>
}
