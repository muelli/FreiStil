// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12g, rule 3). Read-only for the implementing worker.
// The activity joins the screens: home, scan and settings; back returns home; settings take effect.
package io.github.muelli.freistil

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3CgmDriver
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.service.Libre3SensorService
import io.github.muelli.freistil.service.Libre3ServiceGraph
import io.github.muelli.freistil.settings.Libre3Settings
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityTest {

    /** No stored sensor; the real graph needs the Keystore, which Robolectric does not have. */
    class NoSensorGraph : ExternalResource() {
        private var saved: Libre3ServiceGraph? = null
        override fun before() {
            saved = Libre3SensorService.graph
            Libre3SensorService.graph = object : Libre3ServiceGraph {
                override fun driver(context: Context): Libre3CgmDriver = error("not used")
                override fun storedSensorAddress(context: Context): String? = null
            }
        }
        override fun after() {
            saved?.let { Libre3SensorService.graph = it }
        }
    }

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(NoSensorGraph()).around(compose)

    private val newSensorWarning = "A new sensor starts its 14 days at the first scan."

    @Test
    fun withoutASensorTheHomeScreenAsksForAScan() {
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun theScanButtonOpensTheScanScreenAndBackReturns() {
        compose.onNodeWithText("Scan sensor").performClick()
        compose.onNodeWithText(newSensorWarning).assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun theSystemBackReturnsFromTheScanScreen() {
        compose.onNodeWithText("Scan sensor").performClick()
        // The back callback turns on after the next composition.
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        assertThat(compose.activity.isFinishing).isFalse()
    }

    @Test
    fun theSettingsButtonOpensTheSettingsAndBackReturns() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
        // The alarm sound test is only in the demo app (WP30, D81).
        compose.onNodeWithText("Alarm sounds").assertDoesNotExist()
        // The main app offers the broadcast (WP23, D71).
        compose.onNodeWithText("Send to other apps").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    // WP32b, D87: the statistics open from the home screen. Without readings they say so.
    @Test
    fun theStatisticsButtonOpensTheStatisticsAndBackReturns() {
        compose.onNodeWithContentDescription("Statistics").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("No readings in this time range.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun aChosenUnitIsStored() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("mmol/L").performClick()
        compose.waitForIdle()
        assertThat(Libre3Settings(RuntimeEnvironment.getApplication()).unit).isEqualTo(Libre3GlucoseUnit.MMOL)
        compose.onAllNodesWithText("mmol/L").fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun aChosenLogLevelIsStoredAndUsedAtOnce() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("TRACE").performScrollTo().performClick()
        compose.waitForIdle()
        assertThat(Libre3Settings(RuntimeEnvironment.getApplication()).logLevel).isEqualTo(Libre3LogLevel.TRACE)
        assertThat(Libre3Log.minLevel).isEqualTo(Libre3LogLevel.TRACE)
    }

    @Test
    fun theActivityHasNoFixedOrientation() {
        val info = compose.activity.packageManager.getActivityInfo(compose.activity.componentName, 0)
        assertThat(info.screenOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }
}
