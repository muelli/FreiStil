// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP45c, rule 3). Read-only for the implementing worker.
// D108: the notes as CSV, in the style of the readings export (D21), oldest first.
// The home graph marks the notes of its window.
package io.github.muelli.freistil.export

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.HomeSamples
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.settings.SettingsScreen
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3HomeStateMapper
import io.github.muelli.freistil.ui.Libre3NoteMark
import java.io.StringWriter
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class Libre3NotesExportTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        // 2027-01-15 12:00:00 UTC.
        const val NOW = 1_800_014_400_000L
        const val MINUTE = 60_000L
        val BERLIN: TimeZone = TimeZone.getTimeZone("Europe/Berlin")
    }

    private var saved: Locale? = null

    @Before
    fun germanLocale() {
        // The export must not use the decimal comma of the phone locale.
        saved = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
    }

    @After
    fun restoreLocale() = Locale.setDefault(saved!!)

    private fun csv(vararg notes: Libre3Note): List<String> {
        val out = StringWriter()
        Libre3NotesCsvExport.write(notes.toList(), out, BERLIN)
        return out.toString().split("\n")
    }

    @Test
    fun theHeader() {
        assertThat(Libre3NotesCsvExport.HEADER).isEqualTo("time_utc,time_local,kind,amount,unit,text")
        assertThat(csv()).containsExactly(Libre3NotesCsvExport.HEADER, "").inOrder()
    }

    @Test
    fun oneLinePerNoteOldestFirst() {
        val lines = csv(
            Libre3Note(2L, NOW, Libre3NoteKind.RAPID_INSULIN, 4.5, ""),
            Libre3Note(1L, NOW - 10 * MINUTE, Libre3NoteKind.FOOD, 45.0, "lunch"),
        )
        assertThat(lines).containsExactly(
            Libre3NotesCsvExport.HEADER,
            "2027-01-15T11:50:00Z,2027-01-15 12:50:00,food,45,g,lunch",
            "2027-01-15T12:00:00Z,2027-01-15 13:00:00,rapid_insulin,4.5,U,",
            "",
        ).inOrder()
    }

    @Test
    fun everyKindHasItsUnit() {
        val lines = csv(
            Libre3Note(1L, NOW, Libre3NoteKind.LONG_INSULIN, 12.0, ""),
            Libre3Note(2L, NOW + MINUTE, Libre3NoteKind.EXERCISE, 30.0, ""),
            Libre3Note(3L, NOW + 2 * MINUTE, Libre3NoteKind.NOTE, null, "sick"),
            Libre3Note(4L, NOW + 3 * MINUTE, Libre3NoteKind.FOOD, null, ""),
        )
        assertThat(lines[1]).endsWith(",long_insulin,12,U,")
        assertThat(lines[2]).endsWith(",exercise,30,min,")
        // No amount: amount and unit stay empty.
        assertThat(lines[3]).endsWith(",note,,,sick")
        assertThat(lines[4]).endsWith(",food,,,")
    }

    @Test
    fun textWithACommaQuoteOrLineBreakIsQuoted() {
        val lines = csv(Libre3Note(1L, NOW, Libre3NoteKind.NOTE, null, "pizza, \"large\"\nlate"))
        assertThat(lines.drop(1).joinToString("\n")).endsWith(",note,,,\"pizza, \"\"large\"\"\nlate\"\n")
    }

    @Test
    fun theFileName() {
        assertThat(Libre3NotesCsvExport.fileName(NOW, BERLIN)).isEqualTo("freistil-notes-2027-01-15.csv")
    }

    @Test
    fun theSettingsOfferTheNotesExport() {
        var exports = 0
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    onExportNotes = { exports++ },
                )
            }
        }
        compose.onNodeWithText("Export notes (CSV)").performScrollTo().performClick()
        assertThat(exports).isEqualTo(1)
    }

    @Test
    fun withoutAHandlerTheSettingsHaveNoNotesExport() {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("Export notes (CSV)").assertDoesNotExist()
    }

    // Graph marks.

    private fun map(notes: List<Libre3Note>, hasSensor: Boolean = true) =
        Libre3HomeStateMapper.map(
            hasSensor, Libre3WarmupState(Phase.READY), Libre3DisplayReading(NOW - MINUTE, 123, "Flat"),
            listOf(Libre3DisplayReading(NOW - MINUTE, 123, "Flat")), NOW, Libre3GlucoseUnit.MGDL, Locale.US,
            notes = notes,
        )

    @Test
    fun theGraphMarksTheNotesOfItsWindow() {
        val inside = Libre3Note(1L, NOW - 60 * MINUTE, Libre3NoteKind.FOOD, 45.0, "")
        val outside = Libre3Note(2L, NOW - 13 * 60 * MINUTE, Libre3NoteKind.FOOD, 45.0, "")
        val ui = map(listOf(outside, inside))
        assertThat(ui.noteMarks).containsExactly(Libre3NoteMark(NOW - 60 * MINUTE, Libre3NoteKind.FOOD))
    }

    @Test
    fun noSensorNoMarks() {
        val note = Libre3Note(1L, NOW - 60 * MINUTE, Libre3NoteKind.FOOD, 45.0, "")
        assertThat(map(listOf(note), hasSensor = false).noteMarks).isEmpty()
    }

    @Test
    fun theScreenshotSampleHasMarks() {
        assertThat(HomeSamples.fresh.noteMarks.map { it.kind })
            .containsExactly(Libre3NoteKind.FOOD, Libre3NoteKind.RAPID_INSULIN)
    }
}
