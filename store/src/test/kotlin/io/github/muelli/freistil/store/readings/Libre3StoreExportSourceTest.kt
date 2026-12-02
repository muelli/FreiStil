// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP16a, rule 3). Read-only for the implementing worker.
// D21: the export gives every stored row, oldest first, also warm-up rows and rows without a value.
package io.github.muelli.freistil.store.readings

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.Libre3StoreFactory
import java.util.concurrent.Executors
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class Libre3StoreExportSourceTest {

    private lateinit var db: Libre3ReadingsDatabase

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun close() = db.close()

    private fun store(vararg rows: Libre3ReadingEntity) = rows.forEach { db.readings().storeIfHigherRank(it) }

    @Test
    fun anEmptyStoreGivesNoRows() {
        assertThat(Libre3StoreExportSource(db.readings()).all()).isEmpty()
    }

    @Test
    fun everyRowIsGivenOldestFirstWithAllFields() {
        store(
            Libre3ReadingEntity("B", 200, 7_000_000L, null, 900, Libre3ReadingSource.HISTORICAL, null, null, true),
            Libre3ReadingEntity("A", 30, 5_000_000L, 140, 1100, Libre3ReadingSource.REALTIME, "Flat", 0.5, false),
            Libre3ReadingEntity("A", 31, 6_000_000L, 141, 1110, Libre3ReadingSource.CLINICAL, null, -1.25, true),
        )
        assertThat(Libre3StoreExportSource(db.readings()).all()).containsExactly(
            Libre3StoredReading("A", 30, 5_000_000L, 140, 1100, "REALTIME", "Flat", 0.5, false),
            Libre3StoredReading("A", 31, 6_000_000L, 141, 1110, "CLINICAL", null, -1.25, true),
            Libre3StoredReading("B", 200, 7_000_000L, null, 900, "HISTORICAL", null, null, true),
        ).inOrder()
    }

    @Test
    fun theFactoryGivesAnExportSourceOnTheAppDatabase() {
        val source = Libre3StoreFactory.exportSource(RuntimeEnvironment.getApplication())
        // Room refuses the main thread for the real database.
        val rows = Executors.newSingleThreadExecutor().submit<List<Libre3StoredReading>> { source.all() }.get()
        assertThat(rows).isEmpty()
    }
}
