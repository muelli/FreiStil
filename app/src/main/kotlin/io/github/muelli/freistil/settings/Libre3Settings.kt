// SPDX-License-Identifier: AGPL-3.0-or-later
// User settings: glucose unit and log level, kept in plain shared preferences.
package io.github.muelli.freistil.settings

import android.content.Context
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit

class Libre3Settings(context: Context) {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /** The glucose unit. Default: mg/dL. */
    var unit: Libre3GlucoseUnit
        get() = enumOrDefault(KEY_UNIT, Libre3GlucoseUnit.MGDL)
        set(value) {
            prefs.edit().putString(KEY_UNIT, value.name).commit()
        }

    /** The log level. Default: INFO. */
    var logLevel: Libre3LogLevel
        get() = enumOrDefault(KEY_LOG_LEVEL, Libre3LogLevel.INFO)
        set(value) {
            prefs.edit().putString(KEY_LOG_LEVEL, value.name).commit()
        }

    /** Wallpaper colours for the theme (D117). Default: on. The charts keep fixed colours. */
    var dynamicColor: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        set(value) {
            prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, value).commit()
        }

    /** The target range of D106. An invalid stored pair gives the default. */
    var targetRange: Libre3TargetRange
        get() {
            val default = Libre3TargetRange()
            val stored = Libre3TargetRange(
                lowMgdl = prefs.getInt(KEY_TARGET_LOW, default.lowMgdl),
                highMgdl = prefs.getInt(KEY_TARGET_HIGH, default.highMgdl),
            )
            return if (stored.isValid) stored else default
        }
        set(value) {
            prefs.edit()
                .putInt(KEY_TARGET_LOW, value.lowMgdl)
                .putInt(KEY_TARGET_HIGH, value.highMgdl)
                .commit()
        }

    // An unknown stored name gives the default.
    private inline fun <reified E : Enum<E>> enumOrDefault(key: String, default: E): E {
        val stored = prefs.getString(key, null) ?: return default
        return enumValues<E>().firstOrNull { it.name == stored } ?: default
    }

    companion object {
        const val FILE_NAME = "freistil_settings"
        const val KEY_UNIT = "unit"
        const val KEY_LOG_LEVEL = "log_level"
        const val KEY_TARGET_LOW = "target_low"
        const val KEY_TARGET_HIGH = "target_high"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
    }
}
