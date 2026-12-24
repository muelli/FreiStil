// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP52, rule 3). Read-only for the implementing worker.
// Without an account ID, the scan screen tells this and links to the setting.
package io.github.muelli.freistil.scan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScanAccountHintTest {

    @get:Rule
    val compose = createComposeRule()

    private val hint = "No account ID is set. A new sensor then accepts only this installation of " +
        "FreiStil. Set an account ID before the scan to keep access after a reinstall."
    private val button = "Set account ID"

    private var clicks = 0

    private fun show(state: Libre3ScanState, linked: Boolean = true) {
        compose.setContent {
            FreiStilTheme {
                ScanScreen(state, onSetAccount = if (linked) ({ clicks++ }) else null)
            }
        }
    }

    @Test
    fun beforeTheScanTheHintAndTheButtonAreShown() {
        show(Libre3ScanState.Waiting)
        compose.onNodeWithText(hint).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(button).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theButtonCallsTheLink() {
        show(Libre3ScanState.Waiting)
        compose.onNodeWithText(button).performScrollTo().performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun afterAFailureTheHintStays() {
        show(Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB1))
        compose.onNodeWithText(hint).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun withoutALinkNoHintIsShown() {
        show(Libre3ScanState.Waiting, linked = false)
        compose.onNodeWithText(hint).assertDoesNotExist()
        compose.onNodeWithText(button).assertDoesNotExist()
    }

    @Test
    // The sensor has its ID.
    fun afterAStoredSensorNoHintIsShown() {
        show(Libre3ScanState.Done)
        compose.onNodeWithText(hint).assertDoesNotExist()
    }
}
