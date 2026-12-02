// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13b, rule 3). Read-only for the implementing worker.
// Settings show the key-material state. Only a flavour with import offers the import button.
package io.github.muelli.freistil.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialState
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsKeyMaterialTest {

    @get:Rule
    val compose = createComposeRule()

    private var imports = 0

    private fun show(state: Libre3KeyMaterialState?, canImport: Boolean) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    keyMaterial = state,
                    onImport = if (canImport) ({ imports++ }) else null,
                )
            }
        }
    }

    @Test
    fun missingMaterialOffersTheImport() {
        show(Libre3KeyMaterialState.MISSING, canImport = true)
        compose.onNodeWithText("Key material").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No key material is imported.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Import key material").performScrollTo().performClick()
        assertThat(imports).isEqualTo(1)
    }

    @Test
    fun importedMaterialSaysSo() {
        show(Libre3KeyMaterialState.IMPORTED, canImport = true)
        compose.onNodeWithText("Key material is imported.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Import key material").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun bundledMaterialHasNoImport() {
        show(Libre3KeyMaterialState.BUNDLED, canImport = false)
        compose.onNodeWithText("Bundled with this app.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Import key material").assertDoesNotExist()
    }

    @Test
    fun withoutAStateTheSectionIsHidden() {
        show(null, canImport = false)
        compose.onNodeWithText("Key material").assertDoesNotExist()
    }
}
