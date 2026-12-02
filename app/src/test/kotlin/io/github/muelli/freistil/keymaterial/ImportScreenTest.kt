// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13b, rule 3). Read-only for the implementing worker.
// The import screen shows one text per state. Failed lists at most three file names.
package io.github.muelli.freistil.keymaterial

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ImportScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var chosen = 0
    private var restarted = 0
    private var back = 0

    private fun show(state: Libre3ImportState) {
        compose.setContent {
            FreiStilTheme {
                ImportScreen(state, onChoose = { chosen++ }, onRestart = { restarted++ }, onBack = { back++ })
            }
        }
    }

    private fun shows(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun absent(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    @Test
    fun idleWithoutMaterialExplainsAndOffersTheFilePicker() {
        show(Libre3ImportState.Idle(imported = false))
        shows("Key material")
        shows(
            "Choose the ZIP file with the key material. FreiStil checks every file against its " +
                "SHA-256 hash before it saves anything.",
        )
        shows("No key material is imported.")
        compose.onNodeWithText("Choose ZIP file").performClick()
        assertThat(chosen).isEqualTo(1)
    }

    @Test
    fun idleWithMaterialSaysSoAndStillOffersTheFilePicker() {
        show(Libre3ImportState.Idle(imported = true))
        shows("Key material is imported.")
        shows("Choose ZIP file")
    }

    @Test
    fun checkingHidesTheFilePicker() {
        show(Libre3ImportState.Checking)
        shows("Checking the file.")
        absent("Choose ZIP file")
    }

    @Test
    fun doneOffersTheRestart() {
        show(Libre3ImportState.Done)
        shows("Key material is imported. FreiStil must restart to use it.")
        absent("Choose ZIP file")
        compose.onNodeWithText("Restart now").performClick()
        assertThat(restarted).isEqualTo(1)
    }

    @Test
    fun notAZipSaysSoAndOffersAnotherTry() {
        show(Libre3ImportState.Failed(Libre3ImportResult.NotAZip))
        shows("This file is not a ZIP file.")
        shows("Choose ZIP file")
    }

    @Test
    fun tooLargeSaysSo() {
        show(Libre3ImportState.Failed(Libre3ImportResult.TooLarge))
        shows("A file in the ZIP is too large.")
    }

    @Test
    fun unreadableSaysSo() {
        show(Libre3ImportState.Unreadable)
        shows("FreiStil cannot read this file.")
        shows("Choose ZIP file")
    }

    @Test
    fun missingFilesAreNamed() {
        show(Libre3ImportState.Failed(Libre3ImportResult.Missing(listOf("a.bin"))))
        shows("Missing files (1): a.bin")
    }

    @Test
    fun moreThanThreeNamesAreShortened() {
        show(Libre3ImportState.Failed(Libre3ImportResult.Missing(listOf("a", "b", "c", "d", "e"))))
        shows("Missing files (5): a, b, c, and more")
    }

    @Test
    fun mismatchedFilesAreNamedWithAHint() {
        show(Libre3ImportState.Failed(Libre3ImportResult.Mismatch(listOf("x.bin", "y.bin"))))
        shows("Files that do not match (2): x.bin, y.bin. The ZIP is probably from another version.")
    }

    @Test
    fun backIsReachable() {
        show(Libre3ImportState.Idle(imported = false))
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(back).isEqualTo(1)
    }
}
