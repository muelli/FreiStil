// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19a, rule 3). Read-only for the implementing worker.
// D57: the mirror and the other apps' line are off by default. The settings survive a new instance.
package io.github.muelli.freistil.health

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3HealthPrefsTest {

    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun theMirrorIsOffAndNoSyncIsDueByDefault() {
        val prefs = Libre3HealthPrefs(app)
        assertThat(prefs.enabled).isFalse()
        assertThat(prefs.needsFullSync).isFalse()
        assertThat(prefs.showOthers).isFalse()
    }

    @Test
    fun bothSettingsArePersisted() {
        Libre3HealthPrefs(app).apply {
            enabled = true
            needsFullSync = true
            showOthers = true
        }
        val again = Libre3HealthPrefs(app)
        assertThat(again.enabled).isTrue()
        assertThat(again.needsFullSync).isTrue()
        assertThat(again.showOthers).isTrue()
    }
}
