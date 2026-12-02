// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP16b, rule 3). Read-only for the implementing worker.
// D21, D23: settings offer the CSV export of the readings and the export of the log.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.junit4.createComposeRule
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
class SettingsExportTest {

    @get:Rule
    val compose = createComposeRule()

    private var readings = 0
    private var log = 0

    private fun show(withExport: Boolean) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    onExportReadings = if (withExport) ({ readings++ }) else null,
                    onExportLog = if (withExport) ({ log++ }) else null,
                )
            }
        }
    }

    @Test
    fun theExportButtonsCallTheirActions() {
        show(withExport = true)
        compose.onNodeWithText("Export").performScrollTo()
        compose.onNodeWithText("Export readings (CSV)").performScrollTo().performClick()
        compose.onNodeWithText("Export log").performScrollTo().performClick()
        assertThat(readings).isEqualTo(1)
        assertThat(log).isEqualTo(1)
    }

    @Test
    fun withoutActionsTheExportSectionIsHidden() {
        show(withExport = false)
        compose.onNodeWithText("Export readings (CSV)").assertDoesNotExist()
        compose.onNodeWithText("Export log").assertDoesNotExist()
    }
}
