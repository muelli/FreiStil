// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12d1, rule 3). Read-only for the implementing worker.
// User settings: glucose unit (default mg/dL) and log level (default INFO, D23), kept in plain prefs.
package io.github.muelli.freistil.settings

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3SettingsTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun prefs() = context.getSharedPreferences(Libre3Settings.FILE_NAME, Context.MODE_PRIVATE)

    @Test
    fun theDefaultsAreMgdlAndInfo() {
        val settings = Libre3Settings(context)
        assertThat(settings.unit).isEqualTo(Libre3GlucoseUnit.MGDL)
        assertThat(settings.logLevel).isEqualTo(Libre3LogLevel.INFO)
    }

    @Test
    fun aChangedUnitIsKept() {
        Libre3Settings(context).unit = Libre3GlucoseUnit.MMOL
        assertThat(Libre3Settings(context).unit).isEqualTo(Libre3GlucoseUnit.MMOL)
    }

    @Test
    fun aChangedLogLevelIsKept() {
        Libre3Settings(context).logLevel = Libre3LogLevel.TRACE
        assertThat(Libre3Settings(context).logLevel).isEqualTo(Libre3LogLevel.TRACE)
    }

    @Test
    fun anUnknownStoredValueGivesTheDefault() {
        prefs().edit().putString(Libre3Settings.KEY_UNIT, "furlongs").putString(Libre3Settings.KEY_LOG_LEVEL, "LOUD").commit()
        val settings = Libre3Settings(context)
        assertThat(settings.unit).isEqualTo(Libre3GlucoseUnit.MGDL)
        assertThat(settings.logLevel).isEqualTo(Libre3LogLevel.INFO)
    }

    @Test
    fun valuesAreStoredByName() {
        Libre3Settings(context).unit = Libre3GlucoseUnit.MMOL
        Libre3Settings(context).logLevel = Libre3LogLevel.WARN
        assertThat(prefs().getString(Libre3Settings.KEY_UNIT, null)).isEqualTo("MMOL")
        assertThat(prefs().getString(Libre3Settings.KEY_LOG_LEVEL, null)).isEqualTo("WARN")
    }

    @Test
    fun theFileAndKeysAreFixed() {
        assertThat(Libre3Settings.FILE_NAME).isEqualTo("freistil_settings")
        assertThat(Libre3Settings.KEY_UNIT).isEqualTo("unit")
        assertThat(Libre3Settings.KEY_LOG_LEVEL).isEqualTo("log_level")
    }
}
