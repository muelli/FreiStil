// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13b, rule 3). Read-only for the implementing worker.
// When key material is missing, the scan screen leads to the import (only where import exists).
package io.github.muelli.freistil.scan

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScanImportTest {

    @get:Rule
    val compose = createComposeRule()

    private var imports = 0

    private fun show(state: Libre3ScanState, canImport: Boolean) {
        compose.setContent {
            FreiStilTheme { ScanScreen(state, onImport = if (canImport) ({ imports++ }) else null) }
        }
    }

    @Test
    fun missingKeyMaterialOffersTheImport() {
        show(Libre3ScanState.KeyMaterialMissing, canImport = true)
        compose.onNodeWithText("Import key material").performScrollTo().performClick()
        assertThat(imports).isEqualTo(1)
    }

    @Test
    fun withoutImportNoButtonIsShown() {
        show(Libre3ScanState.KeyMaterialMissing, canImport = false)
        compose.onNodeWithText("Import key material").assertDoesNotExist()
    }

    @Test
    fun otherStatesShowNoImportButton() {
        show(Libre3ScanState.Waiting, canImport = true)
        compose.onNodeWithText("Import key material").assertDoesNotExist()
    }
}
