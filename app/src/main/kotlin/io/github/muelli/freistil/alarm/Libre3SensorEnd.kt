// SPDX-License-Identifier: AGPL-3.0-or-later
// Reminds the user before the sensor ends. Each reminder shows once per sensor.
package io.github.muelli.freistil.alarm

import android.content.Context

object Libre3SensorEndRules {
    // Minutes before the end: 24 h, 2 h, 0.
    val LEAD_MINUTES = listOf(24 * 60, 2 * 60, 0)

    private const val MINUTE_MS = 60_000L

    /** The most urgent reminder index that is due and newer than [lastShown], or null. */
    fun due(endsAtMs: Long, nowMs: Long, lastShown: Int): Int? {
        val index = LEAD_MINUTES.indices.lastOrNull {
            nowMs >= endsAtMs - LEAD_MINUTES[it] * MINUTE_MS
        } ?: return null
        return index.takeIf { it > lastShown }
    }
}

/** The last reminder shown for one sensor end. */
data class Libre3SensorEndShown(val endsAtMs: Long, val index: Int)

interface Libre3SensorEndStore {
    fun load(): Libre3SensorEndShown?
    fun save(shown: Libre3SensorEndShown)
}

class Libre3SensorEndPrefsStore(context: Context) : Libre3SensorEndStore {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun load(): Libre3SensorEndShown? {
        if (!prefs.contains(KEY_ENDS_AT)) return null
        return Libre3SensorEndShown(prefs.getLong(KEY_ENDS_AT, 0L), prefs.getInt(KEY_INDEX, -1))
    }

    override fun save(shown: Libre3SensorEndShown) {
        prefs.edit()
            .putLong(KEY_ENDS_AT, shown.endsAtMs)
            .putInt(KEY_INDEX, shown.index)
            .apply()
    }

    companion object {
        const val FILE_NAME = "freistil_sensor_end"
        private const val KEY_ENDS_AT = "ends_at_ms"
        private const val KEY_INDEX = "index"
    }
}

/** Checks the sensor end on each alarm check. Notifies once per reminder. */
class Libre3SensorEndReminder(
    private val endsAt: () -> Long?,
    private val store: Libre3SensorEndStore,
    private val notify: (Int) -> Unit,
) {

    fun check(nowMs: Long) {
        val end = endsAt() ?: return
        val saved = store.load()
        // A state for another sensor does not count.
        val lastShown = if (saved != null && saved.endsAtMs == end) saved.index else -1
        val index = Libre3SensorEndRules.due(end, nowMs, lastShown) ?: return
        notify(index)
        store.save(Libre3SensorEndShown(end, index))
    }
}
