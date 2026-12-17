// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP50, rule 3). Read-only for the implementing worker.
// D121, D73: the demo has no scan, so its launcher shortcuts are Statistics and Logbook only.
package io.github.muelli.freistil.demo

import android.content.pm.ShortcutManager
import android.os.Looper
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.MainActivity
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DemoShortcutsTest {

    @Test
    fun theDemoOffersNoScanShortcut() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val manager = RuntimeEnvironment.getApplication().getSystemService(ShortcutManager::class.java)
            // The app sets them off the main thread.
            val end = System.currentTimeMillis() + 10_000
            while (manager.dynamicShortcuts.isEmpty() && System.currentTimeMillis() < end) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(50)
            }
            val ids = manager.dynamicShortcuts.sortedBy { it.rank }.map { it.id }
            assertThat(ids).containsExactly("statistics", "logbook").inOrder()
        }
    }
}
