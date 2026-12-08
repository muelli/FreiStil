// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP40, rule 3). Read-only for the implementing worker.
// The home screen shows how long the sensor still runs: days from one day up, then hours, then minutes.
package io.github.muelli.freistil

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class HomeSensorEndTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun show(ui: Libre3HomeUi) {
        compose.setContent { FreiStilTheme { HomeScreen(ui, onScan = {}, onSettings = {}) } }
    }

    private fun showMinutes(minutes: Int?) = show(HomeSamples.fresh.copy(sensorRemainingMinutes = minutes))

    @Test
    fun manyDaysLeft() {
        showMinutes(9 * 1440 + 5)
        compose.onNodeWithText("Sensor ends in 9 days").assertIsDisplayed()
    }

    @Test
    fun oneDayLeft() {
        showMinutes(1440 + 300)
        compose.onNodeWithText("Sensor ends in 1 day").assertIsDisplayed()
    }

    @Test
    fun hoursLeft() {
        showMinutes(5 * 60 + 59)
        compose.onNodeWithText("Sensor ends in 5 hours").assertIsDisplayed()
    }

    @Test
    fun oneHourLeft() {
        showMinutes(60)
        compose.onNodeWithText("Sensor ends in 1 hour").assertIsDisplayed()
    }

    @Test
    fun minutesLeft() {
        showMinutes(12)
        compose.onNodeWithText("Sensor ends in 12 minutes").assertIsDisplayed()
    }

    @Test
    fun oneMinuteLeft() {
        showMinutes(1)
        compose.onNodeWithText("Sensor ends in 1 minute").assertIsDisplayed()
    }

    @Test
    fun ended() {
        showMinutes(0)
        compose.onNodeWithText("Sensor has ended").assertIsDisplayed()
    }

    @Test
    fun anUnknownEndShowsNothing() {
        showMinutes(null)
        compose.onNodeWithText("Sensor ends", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Sensor has ended").assertDoesNotExist()
    }
}
