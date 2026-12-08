// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP47c, rule 3). Read-only for the implementing worker.
// D111: a list of reminders with an on/off switch, and an editor for label, time and weekdays.
// No weekday means once. The time moves in steps of 1 hour and 5 minutes and wraps at midnight.
package io.github.muelli.freistil.reminders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.settings.SettingsScreen
import io.github.muelli.freistil.store.reminders.Libre3Reminder
import io.github.muelli.freistil.store.reminders.Libre3ReminderSchedule
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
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
class RemindersScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        val EVERY_DAY: Set<DayOfWeek> = DayOfWeek.entries.toSet()
    }

    @Before
    fun fixedLocale() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private val basal = Libre3Reminder(1L, "Basal", 22 * 60, EVERY_DAY, true)
    private val pen = Libre3Reminder(2L, "", 8 * 60 + 5, setOf(MONDAY, FRIDAY), false)
    private val once = Libre3Reminder(3L, "Call doctor", 14 * 60 + 30, emptySet(), true)

    // List.

    private val toggled = mutableListOf<Pair<Long, Boolean>>()
    private val opened = mutableListOf<Libre3Reminder>()
    private var adds = 0
    private var backs = 0

    private fun list(reminders: List<Libre3Reminder>) {
        compose.setContent {
            FreiStilTheme {
                RemindersScreen(
                    reminders = reminders,
                    onAdd = { adds++ },
                    onOpen = { opened += it },
                    onEnabled = { r, on -> toggled += r.id to on },
                    onBack = { backs++ },
                )
            }
        }
    }

    @Test
    fun anEmptyList() {
        list(emptyList())
        compose.onNodeWithText("Reminders").assertIsDisplayed()
        compose.onNodeWithText("No reminders yet").assertIsDisplayed()
    }

    @Test
    fun theListShowsLabelTimeAndDays() {
        list(listOf(pen, once, basal))
        compose.onNodeWithText("Basal").assertIsDisplayed()
        compose.onNodeWithText("22:00, every day").assertIsDisplayed()
        // An empty label shows the default title.
        compose.onNodeWithText("Reminder").assertIsDisplayed()
        compose.onNodeWithText("08:05, Mon, Fri").assertIsDisplayed()
        compose.onNodeWithText("14:30, once").assertIsDisplayed()
    }

    @Test
    fun theSwitchShowsAndChangesTheState() {
        list(listOf(basal, pen))
        val switches = compose.onAllNodes(isToggleable())
        switches[0].assertIsOn()
        switches[1].assertIsOff()
        switches[1].performClick()
        assertThat(toggled).containsExactly(2L to true)
    }

    @Test
    fun tappingAReminderOpensIt() {
        list(listOf(basal))
        compose.onNodeWithText("Basal").performClick()
        assertThat(opened).containsExactly(basal)
    }

    @Test
    fun addAndBack() {
        list(emptyList())
        compose.onNodeWithContentDescription("Add reminder").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(adds).isEqualTo(1)
        assertThat(backs).isEqualTo(1)
    }

    // Editor.

    private val saved = mutableListOf<Libre3Reminder>()
    private val deleted = mutableListOf<Long>()

    private fun edit(reminder: Libre3Reminder?) {
        compose.setContent {
            FreiStilTheme {
                ReminderEditorScreen(
                    reminder = reminder,
                    onSave = { saved += it },
                    onDelete = { deleted += it },
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun aNewReminderIsAtEightEveryDayAndOn() {
        edit(null)
        compose.onNodeWithText("New reminder").assertIsDisplayed()
        compose.onNodeWithText("08:00").assertIsDisplayed()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertThat(saved).containsExactly(Libre3Reminder(0L, "", 8 * 60, EVERY_DAY, true))
    }

    @Test
    fun theTimeMovesAndWrapsAtMidnight() {
        edit(null)
        repeat(9) { compose.onNodeWithContentDescription("1 hour earlier").performClick() }
        compose.onNodeWithText("23:00").assertIsDisplayed()
        compose.onNodeWithContentDescription("5 minutes later").performClick()
        compose.onNodeWithText("23:05").assertIsDisplayed()
        compose.onNodeWithContentDescription("1 hour later").performClick()
        compose.onNodeWithText("00:05").assertIsDisplayed()
        repeat(2) { compose.onNodeWithContentDescription("5 minutes earlier").performClick() }
        compose.onNodeWithText("23:55").assertIsDisplayed()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertThat(saved.single().minuteOfDay).isEqualTo(23 * 60 + 55)
    }

    @Test
    fun theWeekdaysCanBeChosen() {
        edit(null)
        // All days are on. Turn off all but Sunday.
        for (day in listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat")) {
            compose.onNodeWithText(day).performScrollTo().performClick()
        }
        compose.onNodeWithText("Label").performTextReplacement("Pen needles")
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertThat(saved.single().days).containsExactly(SUNDAY)
        assertThat(saved.single().label).isEqualTo("Pen needles")
    }

    @Test
    fun noWeekdayMeansOnce() {
        edit(null)
        for (day in listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) {
            compose.onNodeWithText(day).performScrollTo().performClick()
        }
        compose.onNodeWithText("Once", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertThat(saved.single().days).isEmpty()
    }

    @Test
    fun aTooLongLabelShowsAnErrorAndIsNotSaved() {
        edit(null)
        compose.onNodeWithText("Label").performTextReplacement("x".repeat(Libre3ReminderSchedule.MAX_LABEL + 1))
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertThat(saved).isEmpty()
        compose.onNodeWithText("This label is too long.").assertIsDisplayed()
    }

    @Test
    fun anExistingReminderKeepsItsIdAndShowsItsValues() {
        edit(pen)
        compose.onNodeWithText("Edit reminder").assertIsDisplayed()
        compose.onNodeWithText("08:05").assertIsDisplayed()
        compose.onNodeWithContentDescription("5 minutes later").performClick()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        assertThat(saved).containsExactly(pen.copy(minuteOfDay = 8 * 60 + 10))
    }

    @Test
    fun anExistingReminderShowsItsLabel() {
        edit(basal)
        compose.onNodeWithText("Label").assertTextContains("Basal")
    }

    @Test
    fun anExistingReminderCanBeDeleted() {
        edit(once)
        compose.onNodeWithText("Delete").performScrollTo().performClick()
        assertThat(deleted).containsExactly(3L)
    }

    @Test
    fun aNewReminderHasNoDeleteButton() {
        edit(null)
        compose.onNodeWithText("Delete").assertDoesNotExist()
    }

    // Settings.

    @Test
    fun theSettingsOpenTheReminders() {
        var opens = 0
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    onReminders = { opens++ },
                )
            }
        }
        compose.onNodeWithText("Reminders").performScrollTo().performClick()
        assertThat(opens).isEqualTo(1)
    }

    @Test
    fun withoutAHandlerTheSettingsHaveNoReminders() {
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
        compose.onNodeWithText("Reminders").assertDoesNotExist()
    }
}
