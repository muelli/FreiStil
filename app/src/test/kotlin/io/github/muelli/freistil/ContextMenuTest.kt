// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP49d2, rule 3). Read-only for the implementing worker.
// D117, desktop mode: a right click or a long press on a list row opens a menu with Edit and Delete.
package io.github.muelli.freistil

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.notes.LogbookScreen
import io.github.muelli.freistil.reminders.RemindersScreen
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import io.github.muelli.freistil.store.reminders.Libre3Reminder
import java.time.DayOfWeek
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-mdpi")
class ContextMenuTest {

    @get:Rule
    val compose = createComposeRule()

    private val lunch = Libre3Note(1L, 1_800_000_000_000L, Libre3NoteKind.FOOD, 45.0, "lunch")
    private val basal = Libre3Reminder(1L, "Basal", 22 * 60, DayOfWeek.entries.toSet(), true)

    private var opened: Any? = null
    private var deleted: Any? = null

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun logbook() = compose.setContent {
        FreiStilTheme {
            LogbookScreen(
                listOf(lunch), onAdd = {}, onOpen = { opened = it }, onBack = {}, onDelete = { deleted = it },
            )
        }
    }

    private fun reminders() = compose.setContent {
        FreiStilTheme {
            RemindersScreen(
                listOf(basal), onAdd = {}, onOpen = { opened = it }, onEnabled = { _, _ -> }, onBack = {},
                onDelete = { deleted = it },
            )
        }
    }

    @Test
    fun aRightClickOnANoteOpensTheMenu() {
        logbook()
        compose.onNodeWithText("lunch").performMouseInput { rightClick() }
        compose.onNodeWithText("Edit").assertIsDisplayed()
        compose.onNodeWithText("Delete").assertIsDisplayed()
        assertThat(opened).isNull()
    }

    @Test
    fun deleteInTheMenuDeletesTheNote() {
        logbook()
        compose.onNodeWithText("lunch").performMouseInput { rightClick() }
        compose.onNodeWithText("Delete").performClick()
        assertThat(deleted).isEqualTo(lunch)
        compose.onNodeWithText("Edit").assertDoesNotExist()
    }

    @Test
    fun editInTheMenuOpensTheNote() {
        logbook()
        compose.onNodeWithText("lunch").performMouseInput { rightClick() }
        compose.onNodeWithText("Edit").performClick()
        assertThat(opened).isEqualTo(lunch)
        assertThat(deleted).isNull()
    }

    @Test
    fun aLongPressOnANoteOpensTheMenu() {
        logbook()
        compose.onNodeWithText("lunch").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").assertIsDisplayed()
        assertThat(opened).isNull()
    }

    @Test
    fun aPlainClickStillOpensTheNote() {
        logbook()
        compose.onNodeWithText("lunch").performClick()
        assertThat(opened).isEqualTo(lunch)
        compose.onNodeWithText("Delete").assertDoesNotExist()
    }

    @Test
    fun aRightClickOnAReminderOpensTheMenu() {
        reminders()
        compose.onNodeWithText("Basal").performMouseInput { rightClick() }
        compose.onNodeWithText("Edit").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        assertThat(deleted).isEqualTo(basal)
        assertThat(opened).isNull()
    }

    @Test
    fun editInTheReminderMenuOpensTheReminder() {
        reminders()
        compose.onNodeWithText("Basal").performTouchInput { longClick() }
        compose.onNodeWithText("Edit").performClick()
        assertThat(opened).isEqualTo(basal)
    }

    @Test
    fun aPlainClickStillOpensTheReminder() {
        reminders()
        compose.onNodeWithText("Basal").performClick()
        assertThat(opened).isEqualTo(basal)
        compose.onNodeWithText("Delete").assertDoesNotExist()
    }
}
