// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12g, rule 3). Read-only for the implementing worker.
// D38 in the userImport flavour: without imported key material the scan screen keeps the reader off.
package io.github.muelli.freistil

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityUserImportTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun withoutKeyMaterialTheScanScreenSaysSo() {
        compose.onNodeWithText("Scan sensor").performClick()
        compose.onNodeWithText("Key material is missing. Import it before you scan a sensor.").assertIsDisplayed()
    }
}
