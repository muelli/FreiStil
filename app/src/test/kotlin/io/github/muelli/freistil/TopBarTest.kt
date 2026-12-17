// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP49c2, rule 3). Read-only for the implementing worker.
// D117: every screen except home has a Material 3 top app bar with the title and, if needed, back.
package io.github.muelli.freistil

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.keymaterial.ImportScreen
import io.github.muelli.freistil.keymaterial.Libre3ImportState
import io.github.muelli.freistil.notes.LogbookScreen
import io.github.muelli.freistil.notes.NoteEditorScreen
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.reminders.ReminderEditorScreen
import io.github.muelli.freistil.reminders.RemindersScreen
import io.github.muelli.freistil.scan.Libre3ScanState
import io.github.muelli.freistil.scan.ScanScreen
import io.github.muelli.freistil.settings.SettingsScreen
import io.github.muelli.freistil.stats.Libre3StatsRange
import io.github.muelli.freistil.stats.StatsScreen
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class TopBarTest {

    @get:Rule
    val compose = createComposeRule()

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun check(title: String, back: Boolean, content: @Composable () -> Unit) {
        compose.setContent { FreiStilTheme { content() } }
        val bar = compose.onNodeWithTag(TOP_BAR_TAG, useUnmergedTree = true)
        bar.assert(hasAnyDescendant(hasText(title) and isHeading))
        if (back) {
            bar.assert(hasAnyDescendant(hasContentDescription("Back")))
        } else {
            bar.assert(!hasAnyDescendant(hasContentDescription("Back")))
        }
        // The small top app bar is 64 dp high.
        val bounds = bar.getUnclippedBoundsInRoot()
        assertThat((bounds.bottom - bounds.top).value).isAtLeast(64f)
        assertThat(compose.onAllNodes(hasTestTag(TOP_BAR_TAG), useUnmergedTree = true).fetchSemanticsNodes())
            .hasSize(1)
    }

    @Composable
    private fun settings(showBack: Boolean) = SettingsScreen(
        unit = Libre3GlucoseUnit.MGDL, logLevel = Libre3LogLevel.INFO,
        onUnit = {}, onLogLevel = {}, onBack = {}, showBack = showBack,
    )

    @Test
    fun settings() = check("Settings", back = true) { settings(showBack = true) }

    @Test
    fun settingsAsATopLevelScreen() = check("Settings", back = false) { settings(showBack = false) }

    @Test
    fun sensorDetails() = check("Sensor details", back = false) {
        SensorInfoScreen(null, 0L, onBack = {}, showBack = false)
    }

    @Test
    fun statistics() = check("Statistics", back = true) {
        StatsScreen(Libre3StatsRange.DAYS_7, null, Libre3GlucoseUnit.MGDL, onRange = {}, onBack = {})
    }

    @Test
    fun logbookWithItsAddAction() {
        check("Logbook", back = false) {
            LogbookScreen(emptyList(), onAdd = {}, onOpen = {}, onBack = {}, showBack = false)
        }
        compose.onNodeWithTag(TOP_BAR_TAG, useUnmergedTree = true)
            .assert(hasAnyDescendant(hasContentDescription("Add note")))
    }

    @Test
    fun noteEditor() = check("New note", back = true) {
        NoteEditorScreen(null, nowMs = 0L, onSave = {}, onDelete = {}, onBack = {})
    }

    @Test
    fun remindersWithTheirAddAction() {
        check("Reminders", back = true) {
            RemindersScreen(emptyList(), onAdd = {}, onOpen = {}, onEnabled = { _, _ -> }, onBack = {})
        }
        compose.onNodeWithTag(TOP_BAR_TAG, useUnmergedTree = true)
            .assert(hasAnyDescendant(hasContentDescription("Add reminder")))
    }

    @Test
    fun reminderEditor() = check("New reminder", back = true) {
        ReminderEditorScreen(null, onSave = {}, onDelete = {}, onBack = {})
    }

    @Test
    fun keyMaterialImport() = check("Key material", back = true) {
        ImportScreen(Libre3ImportState.Idle(imported = false), onChoose = {}, onRestart = {}, onBack = {})
    }

    @Test
    fun scan() = check("Scan sensor", back = true) {
        ScanScreen(Libre3ScanState.Waiting, onBack = {})
    }
}
