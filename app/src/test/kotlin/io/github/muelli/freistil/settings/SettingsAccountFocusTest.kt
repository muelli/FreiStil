// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP52, rule 3). Read-only for the implementing worker.
// From the scan screen, settings open with the account ID field focused.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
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
class SettingsAccountFocusTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(focusAccount: Boolean) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    accountId = "",
                    focusAccount = focusAccount,
                )
            }
        }
    }

    @Test
    // It scrolls into view.
    fun theFieldIsFocusedAndOnScreen() {
        show(focusAccount = true)
        compose.onNode(hasSetTextAction()).assertIsFocused().assertIsDisplayed()
    }

    @Test
    fun withoutTheFlagTheFieldIsNotFocused() {
        show(focusAccount = false)
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
    }
}
