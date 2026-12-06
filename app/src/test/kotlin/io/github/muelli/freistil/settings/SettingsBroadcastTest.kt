// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP23, rule 3). Read-only for the implementing worker.
// D71: the user turns the broadcast on and picks the apps. Null hides the section (demo, D73).
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.broadcast.Libre3BroadcastApp
import io.github.muelli.freistil.broadcast.Libre3BroadcastChoice
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsBroadcastTest {

    @get:Rule
    val compose = createComposeRule()

    private val changes = mutableListOf<Libre3BroadcastChoice>()

    private val apps = listOf(
        Libre3BroadcastApp("org.example.a", "Loop app"),
        Libre3BroadcastApp("org.example.b", "Watch app"),
    )

    private fun show(choice: Libre3BroadcastChoice?) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    broadcast = choice,
                    onBroadcast = { changes += it },
                )
            }
        }
    }

    @Test
    fun withoutAChoiceTheSectionIsHidden() {
        show(null)
        compose.onNodeWithText("Send to other apps").assertDoesNotExist()
    }

    @Test
    fun theSectionExplainsWhatIsSent() {
        show(Libre3BroadcastChoice(enabled = false, apps = apps, chosen = emptySet()))
        compose.onNodeWithText("Send to other apps").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(
            "Sends each new usable reading in the xDrip format to the apps you tick, for example AAPS or a watch app.",
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Send readings").performScrollTo().assertIsOff()
    }

    @Test
    fun theSwitchTurnsTheBroadcastOn() {
        show(Libre3BroadcastChoice(enabled = false, apps = apps, chosen = emptySet()))
        compose.onNodeWithText("Send readings").performScrollTo().performClick()
        assertThat(changes.single()).isEqualTo(Libre3BroadcastChoice(enabled = true, apps = apps, chosen = emptySet()))
    }

    @Test
    fun eachAppHasItsOwnTick() {
        show(Libre3BroadcastChoice(enabled = true, apps = apps, chosen = setOf("org.example.b")))
        compose.onNodeWithText("Loop app").performScrollTo().assertIsOff()
        compose.onNodeWithText("Watch app").performScrollTo().assertIsOn()
        compose.onNodeWithText("Loop app").performScrollTo().performClick()
        assertThat(changes.single().chosen).containsExactly("org.example.a", "org.example.b")
    }

    @Test
    fun untickingRemovesTheApp() {
        show(Libre3BroadcastChoice(enabled = true, apps = apps, chosen = setOf("org.example.b")))
        compose.onNodeWithText("Watch app").performScrollTo().performClick()
        assertThat(changes.single().chosen).isEmpty()
    }

    @Test
    fun withoutReceiversANoteSaysSo() {
        show(Libre3BroadcastChoice(enabled = false, apps = emptyList(), chosen = emptySet()))
        compose.onNodeWithText("No app on this phone receives these readings.").performScrollTo().assertIsDisplayed()
    }
}
