// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

import io.github.muelli.freistil.protocol.backfill.Libre3BackfillCursor
import io.github.muelli.freistil.protocol.backfill.Libre3BackfillState
import io.github.muelli.freistil.protocol.identity.Libre3SensorPrefs

/** Newest stored minute and backfill cursor of one sensor. */
class Libre3StoreBackfillState(
    private val dao: Libre3ReadingDao,
    private val prefs: Libre3SensorPrefs,
) : Libre3BackfillState {

    private companion object {
        // One sensor only. The serial is a value, not a key.
        const val KEY_SERIAL = "backfill_serial"
        const val KEY_OLDEST = "backfill_oldest"
        const val KEY_STEP = "backfill_step"
    }

    override fun newestStoredLifeCount(serial: String): Int? = dao.newestLifeCount(serial)

    override fun loadCursor(serial: String): Libre3BackfillCursor? {
        if (prefs.getString(KEY_SERIAL) != serial) return null
        val oldest = prefs.getInt(KEY_OLDEST, -1)
        val step = prefs.getInt(KEY_STEP, -1)
        if (oldest < 0 || step < 0) return null
        return Libre3BackfillCursor(oldest, step)
    }

    override fun saveCursor(serial: String, cursor: Libre3BackfillCursor) {
        prefs.editAndWait {
            putString(KEY_SERIAL, serial)
            putInt(KEY_OLDEST, cursor.oldestRequestedLifeCount)
            putInt(KEY_STEP, cursor.nextStepMinutes)
        }
    }
}
