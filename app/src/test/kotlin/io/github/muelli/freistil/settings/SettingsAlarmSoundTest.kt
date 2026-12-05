// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP30, rule 3). Read-only for the implementing worker.
// D81: a settings section with three buttons plays, or stops, the alarm sounds.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.alarm.Libre3AlarmTestSound
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsAlarmSoundTest {

    @get:Rule
    val compose = createComposeRule()

    private val played = mutableListOf<Libre3AlarmTestSound>()

    private fun show(withTest: Boolean) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    onTestSound = if (withTest) ({ played += it }) else null,
                )
            }
        }
    }

    @Test
    fun withoutACallbackTheSectionIsHidden() {
        show(withTest = false)
        compose.onNodeWithText("Alarm sounds").assertDoesNotExist()
    }

    @Test
    fun theSectionExplainsBothSounds() {
        show(withTest = true)
        compose.onNodeWithText("Alarm sounds").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(
            "Urgent low uses the alarm sound and plays in silent mode. Other alarms use the notification sound " +
                "and follow the phone mode.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun eachButtonPlaysItsSound() {
        show(withTest = true)
        compose.onNodeWithText("Test urgent low sound").performScrollTo().performClick()
        compose.onNodeWithText("Test alarm sound").performScrollTo().performClick()
        compose.onNodeWithText("Stop sound").performScrollTo().performClick()
        assertThat(played).containsExactly(
            Libre3AlarmTestSound.URGENT,
            Libre3AlarmTestSound.NORMAL,
            Libre3AlarmTestSound.STOP,
        ).inOrder()
    }
}
