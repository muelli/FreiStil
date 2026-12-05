// SPDX-License-Identifier: AGPL-3.0-or-later
// Alarm settings of D79, kept in the plain settings file. An invalid set is never written.
package io.github.muelli.freistil.alarm

import android.content.Context
import io.github.muelli.freistil.settings.Libre3Settings

class Libre3AlarmSettings(context: Context) {

    private val prefs = context.getSharedPreferences(Libre3Settings.FILE_NAME, Context.MODE_PRIVATE)

    /** The stored set. Repeat and snooze are not stored. They keep their defaults. */
    val config: Libre3AlarmConfig
        get() {
            val default = Libre3AlarmConfig()
            return Libre3AlarmConfig(
                enabled = prefs.getBoolean(KEY_ENABLED, default.enabled),
                urgentLowMgdl = prefs.getInt(KEY_URGENT_LOW, default.urgentLowMgdl),
                lowEnabled = prefs.getBoolean(KEY_LOW_ENABLED, default.lowEnabled),
                lowMgdl = prefs.getInt(KEY_LOW, default.lowMgdl),
                highEnabled = prefs.getBoolean(KEY_HIGH_ENABLED, default.highEnabled),
                highMgdl = prefs.getInt(KEY_HIGH, default.highMgdl),
                signalLossEnabled = prefs.getBoolean(KEY_SIGNAL_LOSS_ENABLED, default.signalLossEnabled),
                signalLossMinutes = prefs.getInt(KEY_SIGNAL_LOSS_MINUTES, default.signalLossMinutes),
            )
        }

    /** Writes the set only when it is valid. Returns the result of the write. */
    fun save(config: Libre3AlarmConfig): Boolean {
        if (!Libre3AlarmLimits.isValid(config)) return false
        return prefs.edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putInt(KEY_URGENT_LOW, config.urgentLowMgdl)
            .putBoolean(KEY_LOW_ENABLED, config.lowEnabled)
            .putInt(KEY_LOW, config.lowMgdl)
            .putBoolean(KEY_HIGH_ENABLED, config.highEnabled)
            .putInt(KEY_HIGH, config.highMgdl)
            .putBoolean(KEY_SIGNAL_LOSS_ENABLED, config.signalLossEnabled)
            .putInt(KEY_SIGNAL_LOSS_MINUTES, config.signalLossMinutes)
            .commit()
    }

    private companion object {
        const val KEY_ENABLED = "alarm_enabled"
        const val KEY_URGENT_LOW = "alarm_urgent_low"
        const val KEY_LOW_ENABLED = "alarm_low_enabled"
        const val KEY_LOW = "alarm_low"
        const val KEY_HIGH_ENABLED = "alarm_high_enabled"
        const val KEY_HIGH = "alarm_high"
        const val KEY_SIGNAL_LOSS_ENABLED = "alarm_signal_loss_enabled"
        const val KEY_SIGNAL_LOSS_MINUTES = "alarm_signal_loss_minutes"
    }
}
