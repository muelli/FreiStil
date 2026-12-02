// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19c, rule 3). Read-only for the implementing worker.
// D69: the settings show two Health Connect switches. Without Health Connect they are disabled
// and a text says why. Without health state (null) the section is not shown.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.health.Libre3HealthAvailability
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsHealthTest {

    @get:Rule
    val compose = createComposeRule()

    private val writes = mutableListOf<Boolean>()
    private val others = mutableListOf<Boolean>()

    private fun show(health: Libre3HealthUi?) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    health = health,
                    onHealthWrite = { writes += it },
                    onHealthShowOthers = { others += it },
                )
            }
        }
    }

    @Test
    fun bothSwitchesShowTheirState() {
        show(Libre3HealthUi(Libre3HealthAvailability.AVAILABLE, write = true, showOthers = false))
        compose.onNodeWithText("Health Connect").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Write readings to Health Connect").performScrollTo().assertIsOn().assertIsEnabled()
        compose.onNodeWithText("Show other apps' glucose").performScrollTo().assertIsOff().assertIsEnabled()
    }

    @Test
    fun tappingASwitchAsksForTheOtherState() {
        show(Libre3HealthUi(Libre3HealthAvailability.AVAILABLE, write = false, showOthers = true))
        compose.onNodeWithText("Write readings to Health Connect").performScrollTo().performClick()
        compose.onNodeWithText("Show other apps' glucose").performScrollTo().performClick()
        assertThat(writes).containsExactly(true)
        assertThat(others).containsExactly(false)
    }

    @Test
    fun withoutHealthConnectTheSwitchesAreDisabledWithAReason() {
        show(Libre3HealthUi(Libre3HealthAvailability.NOT_AVAILABLE, write = false, showOthers = false))
        compose.onNodeWithText("Health Connect is not available on this device.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Write readings to Health Connect").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Show other apps' glucose").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun anOldOrMissingHealthConnectAsksForAnInstallOrUpdate() {
        show(Libre3HealthUi(Libre3HealthAvailability.INSTALL_OR_UPDATE, write = false, showOthers = false))
        compose.onNodeWithText("Install or update Health Connect to use it.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Write readings to Health Connect").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun withoutHealthStateThereIsNoSection() {
        show(null)
        compose.onNodeWithText("Health Connect").assertDoesNotExist()
    }
}
