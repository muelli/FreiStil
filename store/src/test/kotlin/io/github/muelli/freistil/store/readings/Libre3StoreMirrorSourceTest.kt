// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19a, rule 3). Read-only for the implementing worker.
// D57: the mirror reads back what the store kept for one minute, and all usable rows for a full sync.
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
class Libre3StoreMirrorSourceTest {

    private lateinit var db: Libre3ReadingsDatabase
    private lateinit var source: Libre3ReadingsMirrorSource

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), Libre3ReadingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        source = Libre3StoreExportSource(db.readings())
    }

    @After
    fun close() = db.close()

    private fun store(vararg rows: Libre3ReadingEntity) = rows.forEach { db.readings().storeIfHigherRank(it) }

    @Test
    fun findGivesTheRowTheStoreKept() {
        store(
            Libre3ReadingEntity("A", 30, 5_000_000L, 140, 1100, Libre3ReadingSource.HISTORICAL, null, null, true),
            Libre3ReadingEntity("A", 30, 5_000_000L, 142, 1120, Libre3ReadingSource.REALTIME, "Flat", 0.5, true),
        )
        assertThat(source.find("A", 30))
            .isEqualTo(Libre3StoredReading("A", 30, 5_000_000L, 142, 1120, "REALTIME", "Flat", 0.5, true))
    }

    @Test
    fun findGivesNullForAnUnknownMinute() {
        store(Libre3ReadingEntity("A", 30, 5_000_000L, 140, 1100, Libre3ReadingSource.REALTIME, null, null, true))
        assertThat(source.find("A", 31)).isNull()
        assertThat(source.find("B", 30)).isNull()
    }

    @Test
    fun findAlsoGivesRowsThatAreNotUsable() {
        store(Libre3ReadingEntity("A", 30, 5_000_000L, 140, 1100, Libre3ReadingSource.REALTIME, null, null, false))
        assertThat(source.find("A", 30)!!.usable).isFalse()
    }

    @Test
    fun allUsableLeavesOutUnusableRowsAndRowsWithoutAValueOldestFirst() {
        store(
            Libre3ReadingEntity("B", 200, 7_000_000L, 150, 900, Libre3ReadingSource.HISTORICAL, null, null, true),
            Libre3ReadingEntity("A", 30, 5_000_000L, 140, 1100, Libre3ReadingSource.REALTIME, "Flat", 0.5, true),
            Libre3ReadingEntity("A", 31, 5_060_000L, 141, 1110, Libre3ReadingSource.REALTIME, null, null, false),
            Libre3ReadingEntity("A", 32, 5_120_000L, null, 1110, Libre3ReadingSource.CLINICAL, null, null, true),
        )
        assertThat(source.allUsable()).containsExactly(
            Libre3StoredReading("A", 30, 5_000_000L, 140, 1100, "REALTIME", "Flat", 0.5, true),
            Libre3StoredReading("B", 200, 7_000_000L, 150, 900, "HISTORICAL", null, null, true),
        ).inOrder()
    }

    @Test
    fun theFactoryGivesAMirrorSourceOnTheAppDatabase() {
        val app = Libre3StoreFactory.mirrorSource(RuntimeEnvironment.getApplication())
        val rows = Executors.newSingleThreadExecutor().submit<List<Libre3StoredReading>> { app.allUsable() }.get()
        assertThat(rows).isEmpty()
    }
}
