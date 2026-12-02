// SPDX-License-Identifier: AGPL-3.0-or-later
// Health Connect mirror settings, kept in plain shared preferences. Both default to off.
package io.github.muelli.freistil.health

import android.content.Context

class Libre3HealthPrefs(context: Context) : Libre3HealthSettings {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /** Default: false. */
    override var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).commit()
        }

    /** Default: false. */
    override var needsFullSync: Boolean
        get() = prefs.getBoolean(KEY_NEEDS_FULL_SYNC, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NEEDS_FULL_SYNC, value).commit()
        }

    /** Default: false. */
    override var showOthers: Boolean
        get() = prefs.getBoolean(KEY_SHOW_OTHERS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_OTHERS, value).commit()
        }

    companion object {
        const val FILE_NAME = "health"
        const val KEY_ENABLED = "enabled"
        const val KEY_NEEDS_FULL_SYNC = "needs_full_sync"
        const val KEY_SHOW_OTHERS = "show_others"
    }
}
