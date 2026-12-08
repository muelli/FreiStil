// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP47a, rule 3). Read-only for the implementing worker.
// D111: reminders at a local time of day, on some weekdays or once. A "reminders" table in the
// readings database. Version 3 adds the table. An automatic migration keeps readings and notes.
package io.github.muelli.freistil.store.reminders

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.Libre3StoreFactory
import io.github.muelli.freistil.store.readings.Libre3ReadingsDatabase
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Executors
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class Libre3RemindersTest {

    private companion object {
        val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")
        val EVERY_DAY: Set<DayOfWeek> = DayOfWeek.entries.toSet()

        // 08:00 local time.
        const val EIGHT = 8 * 60

        fun ms(utc: String) = Instant.parse(utc).toEpochMilli()
    }

    private fun reminder(
        minute: Int = EIGHT,
        days: Set<DayOfWeek> = EVERY_DAY,
        enabled: Boolean = true,
        label: String = "Change sensor",
    ) = Libre3Reminder(id = 0L, label = label, minuteOfDay = minute, days = days, enabled = enabled)

    private fun next(reminder: Libre3Reminder, nowUtc: String) =
        Libre3ReminderSchedule.nextFireMs(reminder, ms(nowUtc), BERLIN)

    // Next time. 2027-01-15 is a Friday. Berlin is UTC+1 in winter.

    @Test
    fun laterTodayFiresToday() {
        assertThat(next(reminder(), "2027-01-15T06:00:00Z")).isEqualTo(ms("2027-01-15T07:00:00Z"))
    }

    @Test
    fun theNextTimeIsAlwaysAfterNow() {
        assertThat(next(reminder(), "2027-01-15T07:00:00Z")).isEqualTo(ms("2027-01-16T07:00:00Z"))
    }

    @Test
    fun onlyTheChosenWeekdays() {
        // Friday 09:00: the next Monday.
        assertThat(next(reminder(days = setOf(MONDAY)), "2027-01-15T08:00:00Z"))
            .isEqualTo(ms("2027-01-18T07:00:00Z"))
        // Friday 07:00: still today.
        assertThat(next(reminder(days = setOf(MONDAY, FRIDAY)), "2027-01-15T06:00:00Z"))
            .isEqualTo(ms("2027-01-15T07:00:00Z"))
        assertThat(next(reminder(days = setOf(SATURDAY, SUNDAY)), "2027-01-15T06:00:00Z"))
            .isEqualTo(ms("2027-01-16T07:00:00Z"))
    }

    @Test
    fun withoutWeekdaysItFiresOnceAtTheNextTime() {
        val once = reminder(days = emptySet())
        assertThat(next(once, "2027-01-15T06:00:00Z")).isEqualTo(ms("2027-01-15T07:00:00Z"))
        assertThat(next(once, "2027-01-15T08:00:00Z")).isEqualTo(ms("2027-01-16T07:00:00Z"))
    }

    @Test
    fun aDisabledReminderHasNoNextTime() {
        assertThat(next(reminder(enabled = false), "2027-01-15T06:00:00Z")).isNull()
    }

    @Test
    fun midnightAndTheLastMinute() {
        assertThat(next(reminder(minute = 0), "2027-01-15T06:00:00Z")).isEqualTo(ms("2027-01-15T23:00:00Z"))
        assertThat(next(reminder(minute = 1439), "2027-01-15T06:00:00Z")).isEqualTo(ms("2027-01-15T22:59:00Z"))
    }

    @Test
    fun aTimeThatTheClockSkipsFiresAfterTheSkip() {
        // 2027-03-28: 02:00 becomes 03:00. 02:30 does not exist; it fires at 03:30 local.
        assertThat(next(reminder(minute = 150), "2027-03-27T23:00:00Z")).isEqualTo(ms("2027-03-28T01:30:00Z"))
    }

    @Test
    fun aTimeThatTheClockRepeatsFiresOnlyOnce() {
        // 2027-10-31: 03:00 becomes 02:00 again. 02:30 comes twice; it fires at the first one.
        val repeated = reminder(minute = 150)
        assertThat(next(repeated, "2027-10-30T23:00:00Z")).isEqualTo(ms("2027-10-31T00:30:00Z"))
        // After the first 02:30 the next time is the next day, not the second 02:30.
        assertThat(next(repeated, "2027-10-31T00:30:00Z")).isEqualTo(ms("2027-11-01T01:30:00Z"))
    }

    @Test
    fun validTimes() {
        assertThat(Libre3ReminderSchedule.isValid(reminder(minute = 0))).isTrue()
        assertThat(Libre3ReminderSchedule.isValid(reminder(minute = 1439))).isTrue()
        assertThat(Libre3ReminderSchedule.isValid(reminder(minute = -1))).isFalse()
        assertThat(Libre3ReminderSchedule.isValid(reminder(minute = 1440))).isFalse()
    }

    @Test
    fun validLabels() {
        // An empty label is valid. The screen then shows a default text.
        assertThat(Libre3ReminderSchedule.isValid(reminder(label = ""))).isTrue()
        assertThat(Libre3ReminderSchedule.isValid(reminder(label = "x".repeat(Libre3ReminderSchedule.MAX_LABEL))))
            .isTrue()
        assertThat(Libre3ReminderSchedule.isValid(reminder(label = "x".repeat(Libre3ReminderSchedule.MAX_LABEL + 1))))
            .isFalse()
    }

    // Store.

    private lateinit var db: Libre3ReadingsDatabase
    private lateinit var store: Libre3RemindersStore

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = Libre3RoomRemindersStore(db.reminders())
    }

    @After
    fun close() = db.close()

    @Test
    fun anEmptyStoreHasNoReminders() {
        assertThat(store.all()).isEmpty()
        assertThat(store.get(1L)).isNull()
    }

    @Test
    fun addGivesANewIdAndKeepsEveryField() {
        val id = store.add(reminder(minute = 1234, days = setOf(MONDAY, FRIDAY), enabled = false, label = "Pen"))
        assertThat(id).isGreaterThan(0L)
        val expected = Libre3Reminder(id, "Pen", 1234, setOf(MONDAY, FRIDAY), false)
        assertThat(store.all()).containsExactly(expected)
        assertThat(store.get(id)).isEqualTo(expected)
    }

    @Test
    fun everySetOfDaysIsKept() {
        for (days in listOf(emptySet(), setOf(SUNDAY), setOf(SATURDAY, SUNDAY), EVERY_DAY)) {
            val id = store.add(reminder(days = days))
            assertThat(store.get(id)!!.days).isEqualTo(days)
        }
    }

    @Test
    fun allIsSortedByTimeOfDayThenId() {
        val late = store.add(reminder(minute = 1200))
        val early = store.add(reminder(minute = 60))
        val lateToo = store.add(reminder(minute = 1200))
        assertThat(store.all().map { it.id }).containsExactly(early, late, lateToo).inOrder()
    }

    @Test
    fun updateChangesTheReminderWithThatId() {
        val id = store.add(reminder())
        store.update(Libre3Reminder(id, "Basal", 1320, setOf(SUNDAY), false))
        assertThat(store.all()).containsExactly(Libre3Reminder(id, "Basal", 1320, setOf(SUNDAY), false))
    }

    @Test
    fun deleteRemovesOnlyThatReminder() {
        val first = store.add(reminder())
        val second = store.add(reminder())
        store.delete(first)
        assertThat(store.all().map { it.id }).containsExactly(second)
    }

    @Test
    fun theFactoryGivesAStore() {
        // Room refuses queries on the main thread. The app calls the store off the main thread too.
        val worker = Executors.newSingleThreadExecutor()
        try {
            worker.submit {
                val factoryStore = Libre3StoreFactory.remindersStore(RuntimeEnvironment.getApplication())
                val id = factoryStore.add(reminder())
                assertThat(factoryStore.all().map { it.id }).contains(id)
                factoryStore.delete(id)
            }.get()
        } finally {
            worker.shutdown()
        }
    }

    @get:Rule
    val migrations = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        Libre3ReadingsDatabase::class.java,
    )

    @Test
    fun version3KeepsTheReadingsAndNotesOfVersion2() {
        val name = "migration-test-3"
        migrations.createDatabase(name, 2).apply {
            execSQL(
                "INSERT INTO readings (serial, lifeCount, timestampMs, glucoseMgdl, rawValue, source, trend, " +
                    "rateOfChangeMgdlPerMin, usable) VALUES ('0AAAAAAAA', 7, 1000, 120, 1000, 'REALTIME', 'Flat', 0.0, 1)",
            )
            execSQL("INSERT INTO notes (timestampMs, kind, amount, text) VALUES (1000, 'FOOD', 45.0, 'lunch')")
            close()
        }
        val migrated = migrations.runMigrationsAndValidate(name, 3, true)
        migrated.query("SELECT glucoseMgdl FROM readings WHERE lifeCount = 7").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getInt(0)).isEqualTo(120)
        }
        migrated.query("SELECT text FROM notes").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("lunch")
        }
        migrated.query("SELECT COUNT(*) FROM reminders").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getInt(0)).isEqualTo(0)
        }
    }
}
