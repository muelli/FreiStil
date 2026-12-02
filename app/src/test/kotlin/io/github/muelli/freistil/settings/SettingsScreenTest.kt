// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12e, rule 3). Read-only for the implementing worker.
// Settings: glucose unit and log level (D23), one radio row each, usable by keyboard.
package io.github.muelli.freistil.settings

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val units = mutableListOf<Libre3GlucoseUnit>()
    private val levels = mutableListOf<Libre3LogLevel>()
    private var backs = 0

    private fun show(unit: Libre3GlucoseUnit = Libre3GlucoseUnit.MGDL, level: Libre3LogLevel = Libre3LogLevel.INFO) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = unit,
                    logLevel = level,
                    onUnit = { units.add(it) },
                    onLogLevel = { levels.add(it) },
                    onBack = { backs++ },
                )
            }
        }
    }

    @Test
    fun allChoicesAreShown() {
        show()
        compose.onNodeWithText("Settings").assertIsDisplayed()
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
        compose.onNodeWithText("mg/dL").assertIsDisplayed()
        compose.onNodeWithText("mmol/L").assertIsDisplayed()
        compose.onNodeWithText("Log level").performScrollTo().assertIsDisplayed()
        Libre3LogLevel.entries.forEach { compose.onNodeWithText(it.name).performScrollTo().assertIsDisplayed() }
    }

    @Test
    fun theCurrentChoicesAreSelected() {
        show(Libre3GlucoseUnit.MMOL, Libre3LogLevel.TRACE)
        compose.onNodeWithText("mmol/L").assertIsSelected()
        compose.onNodeWithText("mg/dL").assertIsNotSelected()
        compose.onNodeWithText("TRACE").performScrollTo().assertIsSelected()
        compose.onNodeWithText("INFO").performScrollTo().assertIsNotSelected()
    }

    @Test
    fun choosingAUnitReportsIt() {
        show()
        compose.onNodeWithText("mmol/L").performClick()
        assertThat(units).containsExactly(Libre3GlucoseUnit.MMOL)
    }

    @Test
    fun choosingALogLevelReportsIt() {
        show()
        compose.onNodeWithText("TRACE").performScrollTo().performClick()
        assertThat(levels).containsExactly(Libre3LogLevel.TRACE)
    }

    @Test
    fun backLeavesTheScreen() {
        show()
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun theRowsCanTakeKeyboardFocus() {
        show()
        compose.onNodeWithText("mmol/L").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused))
    }

    @Test
    fun aNewStateIsShownAgain() {
        val unit = mutableStateOf(Libre3GlucoseUnit.MGDL)
        compose.setContent { FreiStilTheme { SettingsScreen(unit.value, Libre3LogLevel.INFO, {}, {}, {}) } }
        unit.value = Libre3GlucoseUnit.MMOL
        compose.onNodeWithText("mmol/L").assertIsSelected()
    }
}
