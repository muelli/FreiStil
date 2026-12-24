// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP52, rule 3). Read-only for the implementing worker.
// The scan screen links to the account ID setting while no account ID is set.
package io.github.muelli.freistil

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import io.github.muelli.freistil.MainActivityTest.NoSensorGraph
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScanAccountNavigationTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(NoSensorGraph()).around(compose)

    private val button = "Set account ID"

    @Test
    fun theLinkOpensSettingsWithTheFieldFocused() {
        compose.onNodeWithText("Scan sensor").performClick()
        compose.onNodeWithText(button).performScrollTo().performClick()
        compose.onNodeWithText("LibreView account").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    // Read again per visit.
    fun afterTheIdIsSavedTheHintIsGone() {
        compose.onNodeWithText("Scan sensor").performClick()
        compose.onNodeWithText(button).performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextInput("123456789")
        compose.onNodeWithText("Save account ID").performScrollTo().performClick()
        compose.onNodeWithText("The phone sends the ID of this account.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Scan sensor").performClick()
        compose.onNodeWithText(button).assertDoesNotExist()
    }
}
