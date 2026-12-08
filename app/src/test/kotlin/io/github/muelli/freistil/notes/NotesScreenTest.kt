// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP45b, rule 3). Read-only for the implementing worker.
// D108: a logbook list and a note editor. Amounts are optional. The time moves in steps of 15 minutes.
package io.github.muelli.freistil.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.HomeSamples
import io.github.muelli.freistil.HomeScreen
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class NotesScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        // 2027-01-15 08:00 UTC.
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
    }

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    // Amount parsing.

    @Test
    fun amountsAcceptAPointOrAComma() {
        assertThat(Libre3NoteAmount.parse("4.5")).isEqualTo(4.5)
        assertThat(Libre3NoteAmount.parse("4,5")).isEqualTo(4.5)
        assertThat(Libre3NoteAmount.parse(" 45 ")).isEqualTo(45.0)
    }

    @Test
    fun anEmptyAmountIsNoAmount() {
        assertThat(Libre3NoteAmount.parse("")).isNull()
        assertThat(Libre3NoteAmount.isValid("")).isTrue()
    }

    @Test
    fun badAmountsAreNotValid() {
        for (text in listOf("abc", "0", "-3", "1001", "4.5.6")) {
            assertThat(Libre3NoteAmount.isValid(text)).isFalse()
        }
        assertThat(Libre3NoteAmount.isValid("1000")).isTrue()
    }

    // Logbook.

    private val lunch = Libre3Note(1L, NOW - 60 * MINUTE, Libre3NoteKind.FOOD, 45.0, "lunch")
    private val bolus = Libre3Note(2L, NOW - 55 * MINUTE, Libre3NoteKind.RAPID_INSULIN, 4.5, "")
    private val walk = Libre3Note(3L, NOW - 30 * MINUTE, Libre3NoteKind.EXERCISE, 30.0, "")

    @Test
    fun anEmptyLogbook() {
        compose.setContent { FreiStilTheme { LogbookScreen(emptyList(), onAdd = {}, onOpen = {}, onBack = {}) } }
        compose.onNodeWithText("Logbook").assertIsDisplayed()
        compose.onNodeWithText("No notes yet").assertIsDisplayed()
    }

    @Test
    fun theLogbookShowsEveryNote() {
        compose.setContent {
            FreiStilTheme { LogbookScreen(listOf(walk, bolus, lunch), onAdd = {}, onOpen = {}, onBack = {}) }
        }
        compose.onNodeWithText("Food: 45 g", substring = true).assertIsDisplayed()
        compose.onNodeWithText("lunch", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Rapid insulin: 4.5 U", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Exercise: 30 min", substring = true).assertIsDisplayed()
        compose.onNodeWithText("07:00", substring = true).assertIsDisplayed()
    }

    @Test
    fun tappingANoteOpensIt() {
        val opened = mutableListOf<Libre3Note>()
        compose.setContent {
            FreiStilTheme { LogbookScreen(listOf(lunch), onAdd = {}, onOpen = { opened += it }, onBack = {}) }
        }
        compose.onNodeWithText("lunch", substring = true).performClick()
        assertThat(opened).containsExactly(lunch)
    }

    @Test
    fun theAddButtonAddsANote() {
        var adds = 0
        compose.setContent { FreiStilTheme { LogbookScreen(emptyList(), onAdd = { adds++ }, onOpen = {}, onBack = {}) } }
        compose.onNodeWithContentDescription("Add note").performClick()
        assertThat(adds).isEqualTo(1)
    }

    @Test
    fun backCallsBack() {
        var backs = 0
        compose.setContent { FreiStilTheme { LogbookScreen(emptyList(), onAdd = {}, onOpen = {}, onBack = { backs++ }) } }
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(backs).isEqualTo(1)
    }

    // Editor.

    private val saved = mutableListOf<Libre3Note>()
    private val deleted = mutableListOf<Long>()

    private fun edit(note: Libre3Note?) {
        compose.setContent {
            FreiStilTheme {
                NoteEditorScreen(
                    note = note,
                    nowMs = NOW,
                    onSave = { saved += it },
                    onDelete = { deleted += it },
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun aNewNoteIsFoodNowAndEmpty() {
        edit(null)
        compose.onNodeWithText("New note").assertIsDisplayed()
        compose.onNodeWithText("Carbohydrate (g)").assertIsDisplayed()
        compose.onNodeWithText("Save").performClick()
        assertThat(saved).containsExactly(Libre3Note(0L, NOW, Libre3NoteKind.FOOD, null, ""))
    }

    @Test
    fun theKindChangesTheAmountLabel() {
        edit(null)
        compose.onNodeWithText("Rapid insulin").performClick()
        compose.onNodeWithText("Insulin (U)").assertIsDisplayed()
        compose.onNodeWithText("Long insulin").performClick()
        compose.onNodeWithText("Insulin (U)").assertIsDisplayed()
        compose.onNodeWithText("Exercise").performClick()
        compose.onNodeWithText("Duration (min)").assertIsDisplayed()
        compose.onNodeWithText("Note").performClick()
        compose.onNodeWithText("Duration (min)").assertDoesNotExist()
        compose.onNodeWithText("Insulin (U)").assertDoesNotExist()
        compose.onNodeWithText("Carbohydrate (g)").assertDoesNotExist()
    }

    @Test
    fun aNewNoteWithAllFieldsIsSaved() {
        edit(null)
        compose.onNodeWithText("Rapid insulin").performClick()
        compose.onNodeWithText("Insulin (U)").performTextReplacement("4,5")
        compose.onNodeWithText("Text").performTextReplacement("correction")
        compose.onNodeWithText("Save").performClick()
        assertThat(saved).containsExactly(Libre3Note(0L, NOW, Libre3NoteKind.RAPID_INSULIN, 4.5, "correction"))
    }

    @Test
    fun aFreeNoteHasNoAmount() {
        edit(null)
        compose.onNodeWithText("Carbohydrate (g)").performTextReplacement("30")
        compose.onNodeWithText("Note").performClick()
        compose.onNodeWithText("Save").performClick()
        assertThat(saved.single().amount).isNull()
    }

    @Test
    fun theTimeMovesIn15MinuteStepsButNotIntoTheFuture() {
        edit(null)
        compose.onNodeWithText("08:00", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("15 minutes earlier").performClick()
        compose.onNodeWithContentDescription("15 minutes earlier").performClick()
        compose.onNodeWithText("07:30", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("15 minutes later").performClick()
        compose.onNodeWithContentDescription("15 minutes later").performClick()
        compose.onNodeWithContentDescription("15 minutes later").performClick()
        compose.onNodeWithText("08:00", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Save").performClick()
        assertThat(saved.single().timestampMs).isEqualTo(NOW)
    }

    @Test
    fun aBadAmountShowsAnErrorAndIsNotSaved() {
        edit(null)
        compose.onNodeWithText("Carbohydrate (g)").performTextReplacement("abc")
        compose.onNodeWithText("Save").performClick()
        assertThat(saved).isEmpty()
        compose.onNodeWithText("This amount is not valid.").assertIsDisplayed()
    }

    @Test
    fun anExistingNoteKeepsItsIdAndShowsItsValues() {
        edit(lunch)
        compose.onNodeWithText("Edit note").assertIsDisplayed()
        compose.onNodeWithText("Carbohydrate (g)").assertTextContains("45")
        compose.onNodeWithText("Text").assertTextContains("lunch")
        compose.onNodeWithText("Carbohydrate (g)").performTextReplacement("50")
        compose.onNodeWithText("Save").performClick()
        assertThat(saved).containsExactly(lunch.copy(amount = 50.0))
    }

    @Test
    fun anExistingNoteCanBeDeleted() {
        edit(bolus)
        compose.onNodeWithText("Delete").performClick()
        assertThat(deleted).containsExactly(2L)
    }

    @Test
    fun aNewNoteHasNoDeleteButton() {
        edit(null)
        compose.onNodeWithText("Delete").assertDoesNotExist()
    }

    // Home.

    @Test
    fun theHomeScreenOpensTheLogbook() {
        var opened = 0
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh, onLogbook = { opened++ }) } }
        compose.onNodeWithContentDescription("Logbook").performClick()
        assertThat(opened).isEqualTo(1)
    }
}
