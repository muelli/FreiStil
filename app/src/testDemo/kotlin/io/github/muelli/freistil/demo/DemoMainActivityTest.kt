// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP25c, rule 3). Read-only for the implementing worker.
// D73: the demo app shows made-up readings with a banner, starts no service and offers no scan,
// import or Health Connect, and no account ID (WP28) or alarms (WP29). It offers the alarm sound test (WP30, D81).
package io.github.muelli.freistil.demo

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.R
import io.github.muelli.freistil.store.Libre3StoreFactory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DemoMainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    private fun text(id: Int) = app.getString(id)

    // Room refuses queries on the main thread. The check runs on its own thread.
    private val io = Executors.newSingleThreadExecutor()

    private fun stored() = io.submit<Boolean> { Libre3StoreFactory.readingsReader(app).newest() != null }.get()

    private fun waitForReadings() = compose.waitUntil(timeoutMillis = 60_000) {
        stored() && compose.onAllNodesWithText(text(R.string.no_sensor)).fetchSemanticsNodes().isEmpty()
    }

    @Test
    fun homeShowsTheBannerAndStoredDemoReadings() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForReadings()
            compose.onNodeWithText(text(R.string.demo_banner)).assertExists()
            compose.onAllNodesWithText(text(R.string.home_scan_sensor)).assertCountEquals(0)
        }
    }

    @Test
    fun noPermissionRequestAndNoService() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { assertThat(shadowOf(it).lastRequestedPermission).isNull() }
            assertThat(shadowOf(app).nextStartedService).isNull()
        }
    }

    @Test
    fun settingsOfferNoImportAndNoHealthConnect() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForReadings()
            compose.onNode(hasText(text(R.string.home_settings)) and hasClickAction()).performClick()
            compose.onNodeWithText(text(R.string.settings_unit)).assertExists()
            compose.onAllNodesWithText(text(R.string.import_key_material)).assertCountEquals(0)
            compose.onAllNodesWithText(text(R.string.settings_health)).assertCountEquals(0)
            compose.onAllNodesWithText(text(R.string.settings_account)).assertCountEquals(0)
            compose.onAllNodesWithText(text(R.string.settings_alarms)).assertCountEquals(0)
            // D73: the demo never sends readings to other apps (WP23).
            compose.onAllNodesWithText(text(R.string.settings_broadcast)).assertCountEquals(0)
        }
    }

    @Test
    fun settingsOfferTheAlarmSoundTest() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForReadings()
            compose.onNode(hasText(text(R.string.home_settings)) and hasClickAction()).performClick()
            compose.onNodeWithText(text(R.string.settings_alarm_sounds)).performScrollTo().assertExists()
            compose.onNodeWithText(text(R.string.settings_alarm_sound_urgent)).performScrollTo().assertExists()
        }
    }

    // WP32b, D87: the demo statistics use the generated readings.
    @Test
    fun theStatisticsShowTheDemoReadings() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForReadings()
            compose.onNode(hasText(text(R.string.home_statistics)) and hasClickAction()).performClick()
            compose.waitUntil(timeoutMillis = 60_000) {
                compose.onAllNodesWithText(text(R.string.stats_average)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onAllNodesWithText(text(R.string.stats_empty)).assertCountEquals(0)
        }
    }
}
