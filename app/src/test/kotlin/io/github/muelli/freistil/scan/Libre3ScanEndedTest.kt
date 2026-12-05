// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP31, rule 3). Read-only for the implementing worker.
// D83: the scan screen tells the user that an ended sensor cannot be used again.
package io.github.muelli.freistil.scan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class Libre3ScanEndedTest {

    @get:Rule
    val compose = createComposeRule()

    private val endedText = "This sensor has ended. Scanning again does not help. Use a new sensor."

    @Test
    fun theFlowKeepsTheEndedFlag() {
        val flow = Libre3ScanFlow(keyMaterialReady = { true })
        assertThat(flow.onFailed(Libre3NfcFailure.SENSOR_REFUSED, 0xB0, sensorEnded = true))
            .isEqualTo(Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB0, sensorEnded = true))
    }

    @Test
    fun theEndedFlagIsFalseByDefault() {
        assertThat(Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB1).sensorEnded).isFalse()
    }

    @Test
    fun anEndedSensorWithACodeGetsTheEndedText() {
        val state = Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB0, sensorEnded = true)
        assertThat(Libre3ScanMessages.textFor(state)).isEqualTo(R.string.scan_error_ended)
    }

    @Test
    fun anEndedSensorWithoutACodeGetsTheEndedText() {
        val state = Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, null, sensorEnded = true)
        assertThat(Libre3ScanMessages.textFor(state)).isEqualTo(R.string.scan_error_ended)
    }

    @Test
    fun theScreenShowsTheEndedText() {
        compose.setContent {
            FreiStilTheme {
                ScanScreen(Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, null, sensorEnded = true), onBack = {})
            }
        }
        compose.onNodeWithText(endedText).assertIsDisplayed()
    }
}
