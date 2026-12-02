// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.backfill

/** What the store knows for the backfill plan of one sensor (D44). */
interface Libre3BackfillState {
    fun newestStoredLifeCount(serial: String): Int?
    fun loadCursor(serial: String): Libre3BackfillCursor?
    fun saveCursor(serial: String, cursor: Libre3BackfillCursor)
}
