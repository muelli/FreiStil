// SPDX-License-Identifier: AGPL-3.0-or-later
// Android parts of the D79 alarm: state kept across restarts, and inputs from the store.
package io.github.muelli.freistil.alarm

import android.content.Context
import android.content.SharedPreferences
import io.github.muelli.freistil.store.readings.Libre3ReadingsReader

/** Alarm state in its own preferences file. Each save is committed at once. */
class Libre3AlarmPrefsStore(context: Context) : Libre3AlarmStateStore {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun load(): Libre3AlarmState = Libre3AlarmState(
        active = kind(KEY_ACTIVE),
        lastSoundMs = prefs.getLong(KEY_LAST_SOUND, 0L),
        snoozedKind = kind(KEY_SNOOZED_KIND),
        snoozedUntilMs = prefs.getLong(KEY_SNOOZED_UNTIL, 0L),
    )

    override fun save(state: Libre3AlarmState) {
        prefs.edit()
            .putOrRemove(KEY_ACTIVE, state.active?.name)
            .putLong(KEY_LAST_SOUND, state.lastSoundMs)
            .putOrRemove(KEY_SNOOZED_KIND, state.snoozedKind?.name)
            .putLong(KEY_SNOOZED_UNTIL, state.snoozedUntilMs)
            .commit()
    }

    // An unknown stored name reads as null. It never matches a kind.
    private fun kind(key: String): Libre3AlarmKind? {
        val name = prefs.getString(key, null) ?: return null
        return Libre3AlarmKind.entries.firstOrNull { it.name == name }
    }

    private fun SharedPreferences.Editor.putOrRemove(key: String, value: String?): SharedPreferences.Editor =
        if (value == null) remove(key) else putString(key, value)

    companion object {
        const val FILE_NAME = "freistil_alarm_state"
        private const val KEY_ACTIVE = "active"
        private const val KEY_LAST_SOUND = "lastSoundMs"
        private const val KEY_SNOOZED_KIND = "snoozedKind"
        private const val KEY_SNOOZED_UNTIL = "snoozedUntilMs"
    }
}

/** The sensor that the alarm watches: its activation and its warm-up and wear times. */
data class Libre3AlarmSensor(val activatedAtMs: Long, val warmupMinutes: Int, val wearMinutes: Int)

/** Alarm inputs from the readings store and the sensor. */
class Libre3AlarmStoreInputs(
    private val reader: Libre3ReadingsReader,
    private val sensor: () -> Libre3AlarmSensor?,
) : Libre3AlarmInputSource {

    override fun read(nowMs: Long): Libre3AlarmInput {
        val newest = reader.newest()
        val s = sensor()
        val activeSince = s?.let {
            Libre3AlarmWindow.activeSinceMs(
                it.activatedAtMs, it.warmupMinutes, it.wearMinutes, newest?.timestampMs, nowMs,
            )
        }
        return Libre3AlarmInput(nowMs, activeSince, newest?.timestampMs, newest?.glucoseMgdl)
    }
}
