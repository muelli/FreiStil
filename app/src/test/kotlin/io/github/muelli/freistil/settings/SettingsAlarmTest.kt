// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29b, rule 3). Read-only for the implementing worker.
// Settings show the alarms (D79): switches act at once, limits are typed in the user's unit and saved.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.alarm.Libre3AlarmConfig
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsAlarmTest {

    @get:Rule
    val compose = createComposeRule()

    /** Every set the screen handed to the callback. */
    private val saved = mutableListOf<Libre3AlarmConfig>()

    private fun show(alarms: Libre3AlarmConfig?, unit: Libre3GlucoseUnit = Libre3GlucoseUnit.MGDL) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = unit,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    alarms = alarms,
                    onAlarms = { saved += it; true },
                )
            }
        }
    }

    @Test
    fun withoutAValueTheSectionIsHidden() {
        show(null)
        compose.onNodeWithText("Glucose alarms").assertDoesNotExist()
    }

    @Test
    fun theDefaultsShowInMgdl() {
        show(Libre3AlarmConfig())
        compose.onNodeWithText("Alarms").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Glucose alarms").performScrollTo().assertIsOn()
        compose.onNodeWithText("Urgent low below (mg/dL)").performScrollTo().assertTextContains("55")
        compose.onNodeWithText("Low below (mg/dL)").performScrollTo().assertTextContains("70")
        compose.onNodeWithText("High above (mg/dL)").performScrollTo().assertTextContains("180")
        compose.onNodeWithText("Signal loss after (minutes)").performScrollTo().assertTextContains("20")
        compose.onNodeWithText("Urgent low is always on while alarms are on. It also sounds in silent mode.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theDefaultsShowInMmol() {
        show(Libre3AlarmConfig(), Libre3GlucoseUnit.MMOL)
        compose.onNodeWithText("Urgent low below (mmol/L)").performScrollTo().assertTextContains("3.1")
        compose.onNodeWithText("Low below (mmol/L)").performScrollTo().assertTextContains("3.9")
        compose.onNodeWithText("High above (mmol/L)").performScrollTo().assertTextContains("10.0")
    }

    @Test
    fun aSwitchActsAtOnce() {
        show(Libre3AlarmConfig())
        compose.onNodeWithText("Low alarm").performScrollTo().performClick()
        assertThat(saved).containsExactly(Libre3AlarmConfig(lowEnabled = false))
    }

    @Test
    fun theMainSwitchTurnsAllAlarmsOff() {
        show(Libre3AlarmConfig())
        compose.onNodeWithText("Glucose alarms").performScrollTo().performClick()
        assertThat(saved).containsExactly(Libre3AlarmConfig(enabled = false))
    }

    @Test
    fun aChangedLimitIsSaved() {
        show(Libre3AlarmConfig())
        compose.onNodeWithText("High above (mg/dL)").performScrollTo().performTextReplacement("200")
        compose.onNodeWithText("Save alarm limits").performScrollTo().performClick()
        assertThat(saved).containsExactly(Libre3AlarmConfig(highMgdl = 200))
    }

    @Test
    fun anUnchangedMmolFieldKeepsTheStoredMgdl() {
        // 55 mg/dL shows as 3.1 mmol/L, and 3.1 mmol/L parses as 56 mg/dL. An untouched field keeps 55.
        show(Libre3AlarmConfig(), Libre3GlucoseUnit.MMOL)
        compose.onNodeWithText("Save alarm limits").performScrollTo().performClick()
        assertThat(saved).containsExactly(Libre3AlarmConfig())
    }

    @Test
    fun limitsThatDoNotFitShowAnErrorAndAreNotSaved() {
        show(Libre3AlarmConfig())
        compose.onNodeWithText("High above (mg/dL)").performScrollTo().performTextReplacement("60")
        compose.onNodeWithText("Save alarm limits").performScrollTo().performClick()
        assertThat(saved).isEmpty()
        compose.onNodeWithText("These limits are not valid.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun textThatIsNotANumberShowsAnError() {
        show(Libre3AlarmConfig())
        compose.onNodeWithText("Signal loss after (minutes)").performScrollTo().performTextReplacement("abc")
        compose.onNodeWithText("Save alarm limits").performScrollTo().performClick()
        assertThat(saved).isEmpty()
        compose.onNodeWithText("These limits are not valid.").performScrollTo().assertIsDisplayed()
    }
}
