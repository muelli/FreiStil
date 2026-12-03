// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP24b, rule 3). Read-only for the implementing worker.
// D72: settings share the log and the readings through the share sheet, for upload from the phone.
package io.github.muelli.freistil

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.export.FileProviderReset
import io.github.muelli.freistil.export.Libre3CsvExport
import io.github.muelli.freistil.log.Libre3AndroidLogSink
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityShareTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Before
    fun resetFileProvider() = FileProviderReset.reset()

    // The file is written off the main thread. The share sheet starts after that.
    // The app start can queue a permission request first. Skip it.
    private fun press(button: String): Intent {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText(button).performScrollTo().performClick()
        var chooser: Intent? = null
        compose.waitUntil(10_000) {
            ShadowLooper.idleMainLooper()
            val shadow = shadowOf(compose.activity)
            while (chooser == null) {
                val next = shadow.nextStartedActivity ?: break
                if (next.action == Intent.ACTION_CHOOSER) chooser = next
            }
            chooser != null
        }
        return chooser!!
    }

    @Suppress("DEPRECATION")
    private fun send(chooser: Intent): Intent = chooser.getParcelableExtra(Intent.EXTRA_INTENT)!!

    @Suppress("DEPRECATION")
    private fun text(send: Intent): String {
        val uri: Uri = send.getParcelableExtra(Intent.EXTRA_STREAM)!!
        return compose.activity.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
    }

    @Test
    fun theLogIsSharedAsText() {
        val folder = Libre3AndroidLogSink.folder(compose.activity).apply { mkdirs() }
        folder.resolve(Libre3AndroidLogSink.OLD_FILE_NAME).writeText("2027-01-15T11:00:00.000Z INFO older line\n")
        folder.resolve(Libre3AndroidLogSink.FILE_NAME).writeText("2027-01-15T12:00:00.000Z INFO newer line\n")
        val chooser = press("Share log")
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        val send = send(chooser)
        assertThat(send.type).isEqualTo("text/plain")
        val shared = text(send)
        assertThat(shared).contains("older line")
        assertThat(shared.indexOf("older line")).isLessThan(shared.indexOf("newer line"))
    }

    @Test
    fun theReadingsAreSharedAsCsv() {
        val send = send(press("Share readings (CSV)"))
        assertThat(send.type).isEqualTo("text/csv")
        assertThat(text(send)).startsWith(Libre3CsvExport.HEADER + "\n")
    }

    @Test
    fun theSharedFilesHaveDatedNames() {
        @Suppress("DEPRECATION")
        val uri: Uri = send(press("Share log")).getParcelableExtra(Intent.EXTRA_STREAM)!!
        assertThat(uri.lastPathSegment).matches("freistil-log-\\d{4}-\\d{2}-\\d{2}\\.txt")
    }

    @Test
    fun theExportButtonsStay() {
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Export readings (CSV)").performScrollTo()
        compose.onNodeWithText("Export log").performScrollTo()
    }
}
