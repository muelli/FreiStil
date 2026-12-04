// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP28, rule 3). Read-only for the implementing worker.
// Settings let the user type a LibreView account ID, save it and clear it.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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
class SettingsAccountTest {

    @get:Rule
    val compose = createComposeRule()

    /** Every value the screen handed to the callback. */
    private val saved = mutableListOf<String?>()

    private fun show(accountId: String?, accept: Boolean = true) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    accountId = accountId,
                    onAccountId = { saved += it; accept },
                )
            }
        }
    }

    @Test
    fun withoutAValueTheSectionIsHidden() {
        show(null)
        compose.onNodeWithText("LibreView account").assertDoesNotExist()
    }

    @Test
    fun anEmptyValueShowsThatThePhoneSendsItsOwnId() {
        show("")
        compose.onNodeWithText("LibreView account").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The phone sends its own ID.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aStoredValueIsShownAndSaysItIsUsed() {
        show("123456789")
        compose.onNodeWithText("123456789").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The phone sends the ID of this account.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun saveHandsTheTypedTextToTheCaller() {
        show("")
        compose.onNodeWithText("Account ID").performScrollTo().performTextInput("abc")
        compose.onNodeWithText("Save account ID").performScrollTo().performClick()
        assertThat(saved).containsExactly("abc")
        compose.onNodeWithText("This is not an account ID.").assertDoesNotExist()
    }

    @Test
    fun aRefusedValueShowsAnError() {
        show("", accept = false)
        compose.onNodeWithText("Account ID").performScrollTo().performTextInput("äbc")
        compose.onNodeWithText("Save account ID").performScrollTo().performClick()
        compose.onNodeWithText("This is not an account ID.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun clearHandsNullToTheCallerAndEmptiesTheField() {
        show("123456789")
        compose.onNodeWithText("Clear account ID").performScrollTo().performClick()
        assertThat(saved).containsExactly(null)
        compose.onNodeWithText("123456789").assertDoesNotExist()
    }

    @Test
    fun replacingTheTextAndSavingSendsTheNewText() {
        show("123456789")
        compose.onNodeWithText("123456789").performScrollTo().performTextReplacement("987654321")
        compose.onNodeWithText("Save account ID").performScrollTo().performClick()
        assertThat(saved).containsExactly("987654321")
    }
}
