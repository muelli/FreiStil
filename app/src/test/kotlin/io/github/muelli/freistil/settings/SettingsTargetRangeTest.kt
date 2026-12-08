// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP43, rule 3). Read-only for the implementing worker.
// D106: a target range of its own, default 70 to 180 mg/dL (the consensus time-in-range band).
// Low 54 to 150, high 100 to 400, low below high. The statistics and the home graph use it.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsTargetRangeTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theDefaultsAndLimits() {
        assertThat(Libre3TargetRange()).isEqualTo(Libre3TargetRange(70, 180))
        assertThat(Libre3TargetRange.LOW_RANGE).isEqualTo(54..150)
        assertThat(Libre3TargetRange.HIGH_RANGE).isEqualTo(100..400)
    }

    @Test
    fun validity() {
        assertThat(Libre3TargetRange(70, 180).isValid).isTrue()
        assertThat(Libre3TargetRange(54, 400).isValid).isTrue()
        assertThat(Libre3TargetRange(53, 180).isValid).isFalse()
        assertThat(Libre3TargetRange(70, 401).isValid).isFalse()
        assertThat(Libre3TargetRange(140, 120).isValid).isFalse()
        assertThat(Libre3TargetRange(120, 120).isValid).isFalse()
    }

    @Test
    fun theSettingsKeepTheRange() {
        val settings = Libre3Settings(RuntimeEnvironment.getApplication())
        assertThat(settings.targetRange).isEqualTo(Libre3TargetRange())
        settings.targetRange = Libre3TargetRange(80, 160)
        assertThat(Libre3Settings(RuntimeEnvironment.getApplication()).targetRange)
            .isEqualTo(Libre3TargetRange(80, 160))
    }

    private val saved = mutableListOf<Libre3TargetRange>()

    private fun show(range: Libre3TargetRange?, unit: Libre3GlucoseUnit = Libre3GlucoseUnit.MGDL) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = unit,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    targetRange = range,
                    onTargetRange = { saved += it; true },
                )
            }
        }
    }

    @Test
    fun withoutAValueTheSectionIsHidden() {
        show(null)
        compose.onNodeWithText("Target range").assertDoesNotExist()
    }

    @Test
    fun theDefaultsShowInMgdl() {
        show(Libre3TargetRange())
        compose.onNodeWithText("Target range").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Target low (mg/dL)").performScrollTo().assertTextContains("70")
        compose.onNodeWithText("Target high (mg/dL)").performScrollTo().assertTextContains("180")
    }

    @Test
    fun theDefaultsShowInMmol() {
        show(Libre3TargetRange(), Libre3GlucoseUnit.MMOL)
        compose.onNodeWithText("Target low (mmol/L)").performScrollTo().assertTextContains("3.9")
        compose.onNodeWithText("Target high (mmol/L)").performScrollTo().assertTextContains("10.0")
    }

    @Test
    fun aChangedValueIsSaved() {
        show(Libre3TargetRange())
        compose.onNodeWithText("Target high (mg/dL)").performScrollTo().performTextReplacement("160")
        compose.onNodeWithText("Save target range").performScrollTo().performClick()
        assertThat(saved).containsExactly(Libre3TargetRange(70, 160))
    }

    @Test
    fun anUnchangedMmolFieldKeepsTheStoredMgdl() {
        // 70 mg/dL shows as 3.9 mmol/L, which parses as 70; 180 shows as 10.0, which parses as 180.
        // An untouched field keeps the stored value in any case.
        show(Libre3TargetRange(71, 179), Libre3GlucoseUnit.MMOL)
        compose.onNodeWithText("Save target range").performScrollTo().performClick()
        assertThat(saved).containsExactly(Libre3TargetRange(71, 179))
    }

    @Test
    fun aRangeThatDoesNotFitShowsAnErrorAndIsNotSaved() {
        show(Libre3TargetRange())
        compose.onNodeWithText("Target high (mg/dL)").performScrollTo().performTextReplacement("60")
        compose.onNodeWithText("Save target range").performScrollTo().performClick()
        assertThat(saved).isEmpty()
        compose.onNodeWithText("This target range is not valid.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun textThatIsNotANumberShowsAnError() {
        show(Libre3TargetRange())
        compose.onNodeWithText("Target low (mg/dL)").performScrollTo().performTextReplacement("abc")
        compose.onNodeWithText("Save target range").performScrollTo().performClick()
        assertThat(saved).isEmpty()
        compose.onNodeWithText("This target range is not valid.").performScrollTo().assertIsDisplayed()
    }
}
