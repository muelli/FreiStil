// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP24c, rule 3). Read-only for the implementing worker.
// D72: DEBUG lines show what the backfill asks for and what comes back.
package io.github.muelli.freistil.protocol.backfill

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class Libre3BackfillLogTest {

    @Test
    fun theFirstPlanHasNoCursorAndNoStoredReading() {
        assertThat(Libre3BackfillLog.plan(1000, null, null, Libre3BackfillCursor(990, 10)))
            .isEqualTo("backfill plan: now 1000, newest stored none, cursor none, next cursor 990/10")
    }

    @Test
    fun aLaterPlanShowsTheStoredReadingAndBothCursors() {
        assertThat(Libre3BackfillLog.plan(5000, 4990, Libre3BackfillCursor(850, 20), Libre3BackfillCursor(830, 40)))
            .isEqualTo("backfill plan: now 5000, newest stored 4990, cursor 850/20, next cursor 830/40")
    }

    @Test
    fun aPageShowsItsLifeCountRangeAndSampleCount() {
        val page = Libre3HistoricalPage(900, listOf(100, 101, 102, 103, 104, 105))
        assertThat(Libre3BackfillLog.page(page)).isEqualTo("historic page: life counts 900..925, 6 samples")
    }

    @Test
    fun aClinicalRecordShowsItsLifeCount() {
        val record = Libre3ClinicalRecord(1234, 0x0101, 0x0202, 0x0E03, 0, 140, 120)
        assertThat(Libre3BackfillLog.clinical(record)).isEqualTo("clinical record: life count 1234")
    }
}
