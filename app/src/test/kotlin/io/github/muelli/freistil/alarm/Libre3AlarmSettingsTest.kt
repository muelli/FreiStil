// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29b, rule 3). Read-only for the implementing worker.
// The alarm settings live in the plain settings file. An invalid set is never stored.
package io.github.muelli.freistil.alarm

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.settings.Libre3Settings
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3AlarmSettingsTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    fun aNewInstallHasTheDefaults() {
        assertThat(Libre3AlarmSettings(context).config).isEqualTo(Libre3AlarmConfig())
    }

    @Test
    fun aSavedSetReadsBack() {
        val changed = Libre3AlarmConfig(
            enabled = true, urgentLowMgdl = 50, lowEnabled = false, lowMgdl = 80,
            highEnabled = true, highMgdl = 250, signalLossEnabled = false, signalLossMinutes = 30,
        )
        assertThat(Libre3AlarmSettings(context).save(changed)).isTrue()
        assertThat(Libre3AlarmSettings(context).config).isEqualTo(changed)
    }

    @Test
    fun anInvalidSetIsRefusedAndNothingChanges() {
        assertThat(Libre3AlarmSettings(context).save(Libre3AlarmConfig(lowMgdl = 200))).isFalse()
        assertThat(Libre3AlarmSettings(context).config).isEqualTo(Libre3AlarmConfig())
    }

    @Test
    fun theValuesGoToThePlainSettingsFile() {
        Libre3AlarmSettings(context).save(Libre3AlarmConfig(enabled = false))
        val prefs = context.getSharedPreferences(Libre3Settings.FILE_NAME, Context.MODE_PRIVATE)
        assertThat(prefs.all.keys.any { it.startsWith("alarm_") }).isTrue()
    }

    @Test
    fun repeatAndSnoozeStayAtTheirDefaults() {
        Libre3AlarmSettings(context).save(Libre3AlarmConfig(repeatMinutes = 1, snoozeMinutes = 1))
        val stored = Libre3AlarmSettings(context).config
        assertThat(stored.repeatMinutes).isEqualTo(Libre3AlarmConfig().repeatMinutes)
        assertThat(stored.snoozeMinutes).isEqualTo(Libre3AlarmConfig().snoozeMinutes)
    }
}
