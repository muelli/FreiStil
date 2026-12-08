// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP45a, rule 3). Read-only for the implementing worker.
// D108: notes (food, insulin, exercise, free text) in a "notes" table of the readings database.
// Version 2 adds the table. An automatic migration keeps every stored reading.
package io.github.muelli.freistil.store.notes

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.Libre3StoreFactory
import io.github.muelli.freistil.store.readings.Libre3ReadingsDatabase
import java.util.concurrent.Executors
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class Libre3NotesStoreTest {

    private lateinit var db: Libre3ReadingsDatabase
    private lateinit var notes: Libre3NotesStore

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        notes = Libre3RoomNotesStore(db.notes())
    }

    @After
    fun close() = db.close()

    private fun note(at: Long, kind: Libre3NoteKind = Libre3NoteKind.FOOD, amount: Double? = 45.0, text: String = "") =
        Libre3Note(id = 0L, timestampMs = at, kind = kind, amount = amount, text = text)

    @Test
    fun theKinds() {
        assertThat(Libre3NoteKind.entries.map { it.name })
            .containsExactly("FOOD", "RAPID_INSULIN", "LONG_INSULIN", "EXERCISE", "NOTE").inOrder()
    }

    @Test
    fun anEmptyStoreHasNoNotes() {
        assertThat(notes.all()).isEmpty()
        assertThat(notes.between(0L, Long.MAX_VALUE)).isEmpty()
    }

    @Test
    fun addGivesANewIdAndKeepsEveryField() {
        val id = notes.add(note(1_000L, Libre3NoteKind.RAPID_INSULIN, 4.5, "lunch"))
        assertThat(id).isGreaterThan(0L)
        assertThat(notes.all()).containsExactly(Libre3Note(id, 1_000L, Libre3NoteKind.RAPID_INSULIN, 4.5, "lunch"))
    }

    @Test
    fun theAmountAndTextAreOptional() {
        val id = notes.add(note(1_000L, Libre3NoteKind.NOTE, amount = null, text = ""))
        assertThat(notes.all().single()).isEqualTo(Libre3Note(id, 1_000L, Libre3NoteKind.NOTE, null, ""))
    }

    @Test
    fun allIsNewestFirst() {
        notes.add(note(2_000L))
        notes.add(note(3_000L))
        notes.add(note(1_000L))
        assertThat(notes.all().map { it.timestampMs }).containsExactly(3_000L, 2_000L, 1_000L).inOrder()
    }

    @Test
    fun betweenIsOldestFirstAndIncludesBothEnds() {
        listOf(1_000L, 2_000L, 3_000L, 4_000L).forEach { notes.add(note(it)) }
        assertThat(notes.between(2_000L, 3_000L).map { it.timestampMs }).containsExactly(2_000L, 3_000L).inOrder()
    }

    @Test
    fun updateChangesTheNoteWithThatId() {
        val id = notes.add(note(1_000L))
        notes.update(Libre3Note(id, 1_500L, Libre3NoteKind.EXERCISE, 30.0, "walk"))
        assertThat(notes.all()).containsExactly(Libre3Note(id, 1_500L, Libre3NoteKind.EXERCISE, 30.0, "walk"))
    }

    @Test
    fun deleteRemovesOnlyThatNote() {
        val first = notes.add(note(1_000L))
        val second = notes.add(note(2_000L))
        notes.delete(first)
        assertThat(notes.all().map { it.id }).containsExactly(second)
    }

    @Test
    fun theFactoryGivesAStore() {
        val store = Libre3StoreFactory.notesStore(RuntimeEnvironment.getApplication())
        // Room refuses queries on the main thread. The check runs on its own thread.
        val io = Executors.newSingleThreadExecutor()
        val ids = io.submit<Pair<Long, List<Long>>> {
            val id = store.add(note(5_000L))
            val all = store.all().map { it.id }
            store.delete(id)
            id to all
        }.get()
        io.shutdown()
        assertThat(ids.second).contains(ids.first)
    }

    @get:Rule
    val migrations = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        Libre3ReadingsDatabase::class.java,
    )

    @Test
    fun version2KeepsTheReadingsOfVersion1() {
        val name = "migration-test"
        migrations.createDatabase(name, 1).apply {
            execSQL(
                "INSERT INTO readings (serial, lifeCount, timestampMs, glucoseMgdl, rawValue, source, trend, " +
                    "rateOfChangeMgdlPerMin, usable) VALUES ('0AAAAAAAA', 7, 1000, 120, 1000, 'REALTIME', 'Flat', 0.0, 1)",
            )
            close()
        }
        val migrated = migrations.runMigrationsAndValidate(name, 2, true)
        migrated.query("SELECT glucoseMgdl FROM readings WHERE lifeCount = 7").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getInt(0)).isEqualTo(120)
        }
        migrated.query("SELECT COUNT(*) FROM notes").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getInt(0)).isEqualTo(0)
        }
    }
}
