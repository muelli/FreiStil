// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19c, rule 3). Read-only for the implementing worker.
// D69: the real settings screen shows the Health Connect section. Robolectric has no Health
// Connect, so the switches show as not available and stay off; nothing may crash.
package io.github.muelli.freistil

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityHealthTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun theSettingsShowHealthConnectAsNotAvailableHere() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Health Connect").performScrollTo()
        compose.onNodeWithText("Write readings to Health Connect").performScrollTo().assertIsOff().assertIsNotEnabled()
        compose.onNodeWithText("Show other apps' glucose").performScrollTo().assertIsOff().assertIsNotEnabled()
    }
}
