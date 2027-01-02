// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12e, rule 3). Read-only for the implementing worker.
// The scan screen states the wear warning before the scan (D38) and the result of the scan.
package io.github.muelli.freistil.scan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScanScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val newSensor = "A new sensor starts its wear time at the first scan."
    private val takeover =
        "A running sensor keeps its remaining time. Another app that reads it loses the connection until it scans the sensor again."

    private fun show(state: Libre3ScanState, onBack: () -> Unit = {}) {
        compose.setContent { FreiStilTheme { ScanScreen(state, onBack = onBack) } }
    }

    @Test
    fun beforeTheScanBothWarningsAndTheHintAreShown() {
        show(Libre3ScanState.Waiting)
        compose.onNodeWithText(newSensor).assertIsDisplayed()
        compose.onNodeWithText(takeover).assertIsDisplayed()
        compose.onNodeWithText("Hold the phone against the sensor.").assertIsDisplayed()
    }

    @Test
    fun aFailureKeepsTheWarningsAndShowsTheCode() {
        show(Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB2))
        compose.onNodeWithText("The sensor refused the command (code B2). Scan again.").assertIsDisplayed()
        compose.onNodeWithText(newSensor).assertIsDisplayed()
    }

    @Test
    fun missingKeyMaterialIsShown() {
        show(Libre3ScanState.KeyMaterialMissing)
        compose.onNodeWithText("Key material is missing. Import it before you scan a sensor.").assertIsDisplayed()
    }

    @Test
    fun nfcOffIsShown() {
        show(Libre3ScanState.NfcUnavailable)
        compose.onNodeWithText("NFC is off or not available. Turn on NFC to scan.").assertIsDisplayed()
    }

    @Test
    fun aStoredSensorIsShown() {
        show(Libre3ScanState.Done)
        compose.onNodeWithText("Sensor stored. Connecting.").assertIsDisplayed()
    }

    @Test
    fun backLeavesTheScreen() {
        var backs = 0
        show(Libre3ScanState.Waiting, onBack = { backs++ })
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun storeScreenshot() {
        captureRoboImage(filePath = "../fastlane/metadata/android/en-US/images/phoneScreenshots/6.png") {
            FreiStilTheme { ScanScreen(Libre3ScanState.Waiting) }
        }
    }
}
