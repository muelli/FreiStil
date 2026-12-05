// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12c, rule 3). Read-only for the implementing worker.
// What each state shows as text; the screenshot test shows how it looks.
package io.github.muelli.freistil

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3HomeUi
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun show(ui: Libre3HomeUi, onScan: () -> Unit = {}, onSettings: () -> Unit = {}) {
        compose.setContent { FreiStilTheme { HomeScreen(ui, onScan = onScan, onSettings = onSettings) } }
    }

    @Test
    fun aFreshReadingShowsValueUnitTrendAndAge() {
        show(HomeSamples.fresh)
        compose.onNodeWithText("123").assertIsDisplayed()
        compose.onNodeWithText("mg/dL").assertIsDisplayed()
        compose.onNodeWithContentDescription("Rising").assertIsDisplayed()
        compose.onNodeWithText("2 min ago").assertIsDisplayed()
        compose.onNodeWithText("Receiving data").assertIsDisplayed()
    }

    @Test
    fun mmolIsShownWithItsLabel() {
        show(HomeSamples.fresh.copy(value = "6.8", unit = Libre3GlucoseUnit.MMOL))
        compose.onNodeWithText("6.8").assertIsDisplayed()
        compose.onNodeWithText("mmol/L").assertIsDisplayed()
    }

    @Test
    fun aStaleReadingHidesTheNumberAndSaysSo() {
        show(HomeSamples.stale)
        compose.onNodeWithText("No current value").assertIsDisplayed()
        compose.onNodeWithText("14 min ago").assertIsDisplayed()
        compose.onNodeWithText("123").assertDoesNotExist()
    }

    @Test
    fun anAgeOfZeroSaysNow() {
        show(HomeSamples.fresh.copy(ageMinutes = 0))
        compose.onNodeWithText("Now").assertIsDisplayed()
    }

    @Test
    fun anAgeOfTwoHoursOrMoreIsGivenInHours() {
        show(HomeSamples.stale.copy(ageMinutes = 125))
        compose.onNodeWithText("2 h ago").assertIsDisplayed()
    }

    @Test
    fun noReadingSaysSo() {
        show(HomeSamples.stale.copy(ageMinutes = null, graph = emptyList()))
        compose.onNodeWithText("No reading yet").assertIsDisplayed()
    }

    @Test
    fun warmUpShowsTheStateAndTheMinutesLeft() {
        show(HomeSamples.warmup)
        compose.onNodeWithText("Sensor warming up").assertIsDisplayed()
        compose.onNodeWithText("42 min left").assertIsDisplayed()
    }

    @Test
    fun aFailedLinkShowsTheErrorState() {
        show(HomeSamples.error)
        compose.onNodeWithText("Connection failed").assertIsDisplayed()
        compose.onNodeWithText("No current value").assertIsDisplayed()
    }

    @Test
    fun withoutASensorTheScanButtonStartsTheScan() {
        var scans = 0
        show(HomeSamples.noSensor, onScan = { scans++ })
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        compose.onNodeWithText("Scan sensor").assertIsDisplayed().performClick()
        assertThat(scans).isEqualTo(1)
    }

    @Test
    fun theSettingsButtonIsAlwaysThere() {
        var opened = 0
        show(HomeSamples.fresh, onSettings = { opened++ })
        compose.onNodeWithContentDescription("Settings").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun theButtonsCanTakeKeyboardFocus() {
        show(HomeSamples.noSensor)
        val focusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused)
        compose.onNodeWithText("Scan sensor").assert(focusable)
        compose.onNodeWithContentDescription("Settings").assert(focusable)
    }

    @Test
    fun theGraphHasADescription() {
        show(HomeSamples.fresh)
        compose.onNodeWithContentDescription("Glucose graph").assertIsDisplayed()
    }

    @Test
    fun theSafetyNoticeIsShown() {
        show(HomeSamples.fresh)
        compose.onNodeWithText(
            "Not a medical device. Do not make treatment decisions from this app. Alarms can fail. Do not rely on them alone.",
        ).assertExists()
    }

    @Test
    fun everyTrendHasADescription() {
        val names = mapOf(
            Libre3Trend.FALLING_QUICKLY to "Falling quickly",
            Libre3Trend.FALLING to "Falling",
            Libre3Trend.STABLE to "Stable",
            Libre3Trend.RISING to "Rising",
            Libre3Trend.RISING_QUICKLY to "Rising quickly",
        )
        val current = mutableStateOf(Libre3Trend.STABLE)
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh.copy(trend = current.value)) } }
        names.forEach { (trend, name) ->
            current.value = trend
            compose.onNodeWithContentDescription(name).assertIsDisplayed()
        }
    }

    @Test
    fun theStateTextFollowsThePhase() {
        show(HomeSamples.fresh.copy(phase = Phase.RECONNECTING))
        compose.onNodeWithText("Reconnecting").assertIsDisplayed()
    }
}
