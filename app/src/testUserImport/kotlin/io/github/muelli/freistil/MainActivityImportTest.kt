// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13b, rule 3). Read-only for the implementing worker.
// userImport: settings and the scan screen lead to the import screen; it opens the system file
// picker for ZIP files and reports a picked file. Back returns to the screen that opened it.
package io.github.muelli.freistil

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialInstaller
import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityImportTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    private fun openFromSettings() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Import key material").performScrollTo().performClick()
    }

    @Test
    fun thisFlavourOffersTheImport() {
        assertThat(Libre3KeyMaterialInstaller.importAvailable).isTrue()
    }

    @Test
    fun settingsShowTheStateAndLeadToTheImportScreen() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("No key material is imported.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Import key material").performScrollTo().performClick()
        compose.onNodeWithText("Choose ZIP file").assertIsDisplayed()
    }

    @Test
    fun backFromTheImportReturnsToSettings() {
        openFromSettings()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
    }

    @Test
    fun theSystemBackFromTheImportReturnsToSettings() {
        openFromSettings()
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
        assertThat(compose.activity.isFinishing).isFalse()
    }

    @Test
    fun theScanScreenLeadsToTheImportAndBackGoesHome() {
        compose.onNodeWithText("Scan sensor").performClick()
        compose.onNodeWithText("Import key material").performScrollTo().performClick()
        compose.onNodeWithText("Choose ZIP file").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun chooseOpensTheSystemFilePickerForZipFiles() {
        openFromSettings()
        compose.onNodeWithText("Choose ZIP file").performClick()
        val intent = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertThat(intent.action).isEqualTo(Intent.ACTION_OPEN_DOCUMENT)
        assertThat(intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)!!.toList()).contains("application/zip")
    }

    @Test
    fun aPickedFileThatIsNotAZipIsReportedAndNothingIsSaved() {
        openFromSettings()
        compose.onNodeWithText("Choose ZIP file").performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        val uri = Uri.parse("content://io.github.muelli.freistil.test/junk.zip")
        shadowOf(compose.activity.contentResolver).registerInputStream(uri, ByteArrayInputStream("junk".toByteArray()))
        shadowOf(compose.activity).receiveResult(request, Activity.RESULT_OK, Intent().setData(uri))
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("This file is not a ZIP file.").fetchSemanticsNodes().isNotEmpty()
        }
        assertThat(File(compose.activity.filesDir, "keymaterial").exists()).isFalse()
    }

    @Test
    fun aCancelledPickerChangesNothing() {
        openFromSettings()
        compose.onNodeWithText("Choose ZIP file").performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        shadowOf(compose.activity).receiveResult(request, Activity.RESULT_CANCELED, null)
        compose.onNodeWithText("No key material is imported.").assertIsDisplayed()
        compose.onNodeWithText("Choose ZIP file").assertIsDisplayed()
    }
}
