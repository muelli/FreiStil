// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13b, rule 3). Read-only for the implementing worker.
// bundled: the material ships with the app, so settings say so and offer no import.
package io.github.muelli.freistil

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialInstaller
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityBundledTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun thisFlavourHasNoImport() {
        assertThat(Libre3KeyMaterialInstaller.importAvailable).isFalse()
    }

    @Test
    fun settingsSayTheMaterialIsBundled() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Bundled with this app.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Import key material").assertDoesNotExist()
    }
}
