// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP16b, rule 3). Read-only for the implementing worker.
// D21, D23: the export buttons open the system save picker with a dated file name. The chosen file
// gets the CSV or the log; a short message tells the result. A cancelled picker writes nothing.
package io.github.muelli.freistil

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.export.Libre3CsvExport
import io.github.muelli.freistil.log.Libre3AndroidLogSink
import java.io.ByteArrayOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityExportTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    private fun press(button: String): Intent {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText(button).performScrollTo().performClick()
        return shadowOf(compose.activity).nextStartedActivityForResult.intent
    }

    private fun answer(request: Intent, uri: Uri?) {
        val result = if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK
        shadowOf(compose.activity).receiveResult(request, result, uri?.let { Intent().setData(it) })
    }

    private fun waitForToast(text: String) {
        compose.waitUntil(10_000) {
            ShadowLooper.idleMainLooper()
            ShadowToast.getTextOfLatestToast() == text
        }
    }

    @Test
    fun theReadingsExportAsksForACsvFileWithADatedName() {
        val request = press("Export readings (CSV)")
        assertThat(request.action).isEqualTo(Intent.ACTION_CREATE_DOCUMENT)
        assertThat(request.type).isEqualTo("text/csv")
        assertThat(request.getStringExtra(Intent.EXTRA_TITLE)).matches("freistil-readings-\\d{4}-\\d{2}-\\d{2}\\.csv")
    }

    @Test
    fun theChosenFileGetsTheCsv() {
        val request = press("Export readings (CSV)")
        val uri = Uri.parse("content://io.github.muelli.freistil.test/readings.csv")
        val out = ByteArrayOutputStream()
        shadowOf(compose.activity.contentResolver).registerOutputStream(uri, out)
        answer(request, uri)
        waitForToast("Readings exported.")
        assertThat(out.toString(Charsets.UTF_8)).startsWith(Libre3CsvExport.HEADER + "\n")
    }

    @Test
    fun theLogExportAsksForATextFileAndWritesTheLog() {
        val folder = Libre3AndroidLogSink.folder(compose.activity).apply { mkdirs() }
        folder.resolve("freistil.log").writeText("2027-01-15T12:00:00.000Z INFO test line\n")
        val request = press("Export log")
        assertThat(request.action).isEqualTo(Intent.ACTION_CREATE_DOCUMENT)
        assertThat(request.type).isEqualTo("text/plain")
        assertThat(request.getStringExtra(Intent.EXTRA_TITLE)).matches("freistil-log-\\d{4}-\\d{2}-\\d{2}\\.txt")
        val uri = Uri.parse("content://io.github.muelli.freistil.test/log.txt")
        val out = ByteArrayOutputStream()
        shadowOf(compose.activity.contentResolver).registerOutputStream(uri, out)
        answer(request, uri)
        waitForToast("Log exported.")
        assertThat(out.toString(Charsets.UTF_8)).contains("INFO test line")
    }

    @Test
    fun aFileThatCannotBeOpenedGivesAFailureMessage() {
        val request = press("Export readings (CSV)")
        // No stream is registered for this Uri, so opening it fails.
        answer(request, Uri.parse("content://io.github.muelli.freistil.test/missing.csv"))
        waitForToast("Export failed.")
    }

    @Test
    fun aCancelledPickerWritesNothingAndSaysNothing() {
        val request = press("Export log")
        answer(request, null)
        ShadowLooper.idleMainLooper()
        assertThat(ShadowToast.getTextOfLatestToast()).isNull()
    }
}
