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

    // An unknown stored name gives the default.
    private inline fun <reified E : Enum<E>> enumOrDefault(key: String, default: E): E {
        val stored = prefs.getString(key, null) ?: return default
        return enumValues<E>().firstOrNull { it.name == stored } ?: default
    }

    companion object {
        const val FILE_NAME = "freistil_settings"
        const val KEY_UNIT = "unit"
        const val KEY_LOG_LEVEL = "log_level"
    }
}
