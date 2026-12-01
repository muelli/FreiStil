// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10b, rule 3). Read-only for the implementing worker.
// Rules: overlap of 10 minutes as in LibreCRKit@a86b92f:Apps/LibreCR/Sources/NFCActivationView.swift:1968-1981;
// first window 10 minutes, then a window that doubles each session (D44); clinical too (D45).
package io.github.muelli.freistil.protocol.backfill

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.control.Libre3PatchControlCommand
import io.github.muelli.freistil.protocol.gatt.Libre3BluetoothUuids
import org.junit.jupiter.api.Test

class Libre3BackfillPlannerTest {

    private fun labels(plan: Libre3BackfillPlanner.Plan) = plan.commands.map { it.label }

    private fun historical(lifeCount: Int) = Libre3PatchControlCommand.historicalBackfillFrom(lifeCount).label

    private fun clinical(lifeCount: Int) = Libre3PatchControlCommand.clinicalBackfillFrom(lifeCount).label

    @Test
    fun theConstantsAreTheAgreedOnes() {
        assertThat(Libre3BackfillPlanner.OVERLAP_MINUTES).isEqualTo(10)
        assertThat(Libre3BackfillPlanner.FIRST_WINDOW_MINUTES).isEqualTo(10)
    }

    @Test
    fun theFirstSessionAsksForTheLastTenMinutesOnly() {
        val plan = Libre3BackfillPlanner.plan(currentLifeCount = 1000, newestStoredLifeCount = null, cursor = null)
        assertThat(labels(plan)).containsExactly(historical(990), clinical(990)).inOrder()
        assertThat(plan.cursor).isEqualTo(Libre3BackfillCursor(oldestRequestedLifeCount = 990, nextStepMinutes = 10))
    }

    @Test
    fun aLaterSessionFillsTheRecentGapThenGoesBackOneStep() {
        val plan = Libre3BackfillPlanner.plan(
            currentLifeCount = 1100,
            newestStoredLifeCount = 1080,
            cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 990, nextStepMinutes = 10),
        )
        assertThat(labels(plan)).containsExactly(historical(1070), clinical(1070), historical(980)).inOrder()
        assertThat(plan.cursor).isEqualTo(Libre3BackfillCursor(oldestRequestedLifeCount = 980, nextStepMinutes = 20))
    }

    @Test
    fun theStepDoublesFromSessionToSession() {
        var cursor: Libre3BackfillCursor? = null
        val oldest = mutableListOf<Int>()
        repeat(5) {
            val plan = Libre3BackfillPlanner.plan(currentLifeCount = 5000, newestStoredLifeCount = 4999, cursor = cursor)
            cursor = plan.cursor
            oldest.add(plan.cursor.oldestRequestedLifeCount)
        }
        // 4989, then 10, 20, 40, 80 minutes further back.
        assertThat(oldest).containsExactly(4989, 4979, 4959, 4919, 4839).inOrder()
        assertThat(cursor!!.nextStepMinutes).isEqualTo(160)
    }

    @Test
    fun theStepStopsAtMinuteZero() {
        val plan = Libre3BackfillPlanner.plan(
            currentLifeCount = 400,
            newestStoredLifeCount = 399,
            cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 30, nextStepMinutes = 80),
        )
        assertThat(labels(plan)).containsExactly(historical(389), clinical(389), historical(0)).inOrder()
        assertThat(plan.cursor.oldestRequestedLifeCount).isEqualTo(0)
    }

    @Test
    fun nothingOlderIsAskedForOnceMinuteZeroWasAskedFor() {
        val cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 0, nextStepMinutes = 2560)
        val plan = Libre3BackfillPlanner.plan(currentLifeCount = 9000, newestStoredLifeCount = 8990, cursor = cursor)
        assertThat(labels(plan)).containsExactly(historical(8980), clinical(8980)).inOrder()
        assertThat(plan.cursor).isEqualTo(cursor)
    }

    @Test
    fun aRecentGapOlderThanTheCursorMovesTheCursor() {
        // The store lost its newest rows: the recent request already starts before the cursor.
        val plan = Libre3BackfillPlanner.plan(
            currentLifeCount = 2000,
            newestStoredLifeCount = 500,
            cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 900, nextStepMinutes = 40),
        )
        assertThat(labels(plan)).containsExactly(historical(490), clinical(490), historical(450)).inOrder()
        assertThat(plan.cursor).isEqualTo(Libre3BackfillCursor(oldestRequestedLifeCount = 450, nextStepMinutes = 80))
    }

    @Test
    fun noStoredReadingButACursorUsesTheLastTenMinutes() {
        val plan = Libre3BackfillPlanner.plan(
            currentLifeCount = 3000,
            newestStoredLifeCount = null,
            cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 2000, nextStepMinutes = 20),
        )
        assertThat(labels(plan)).containsExactly(historical(2990), clinical(2990), historical(1980)).inOrder()
    }

    @Test
    fun earlyInTheSensorLifeTheStartIsNeverBelowZero() {
        val plan = Libre3BackfillPlanner.plan(currentLifeCount = 4, newestStoredLifeCount = null, cursor = null)
        assertThat(labels(plan)).containsExactly(historical(0), clinical(0)).inOrder()
        assertThat(plan.cursor.oldestRequestedLifeCount).isEqualTo(0)
    }

    @Test
    fun aNewestStoredReadingWithinTheOverlapStartsAtZero() {
        val plan = Libre3BackfillPlanner.plan(
            currentLifeCount = 70,
            newestStoredLifeCount = 6,
            cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 0, nextStepMinutes = 20),
        )
        assertThat(labels(plan)).containsExactly(historical(0), clinical(0)).inOrder()
    }

    @Test
    fun theStepNeverGrowsBeyondTheLimitOfALifeCount() {
        val cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 60000, nextStepMinutes = 65536)
        val plan = Libre3BackfillPlanner.plan(currentLifeCount = 65000, newestStoredLifeCount = 64999, cursor = cursor)
        assertThat(plan.cursor.oldestRequestedLifeCount).isEqualTo(0)
        assertThat(plan.cursor.nextStepMinutes).isAtMost(65536)
    }

    @Test
    fun eachStepNamesTheChannelItsAnswerArrivesOn() {
        val plan = Libre3BackfillPlanner.plan(
            currentLifeCount = 1100,
            newestStoredLifeCount = 1080,
            cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 990, nextStepMinutes = 10),
        )
        assertThat(plan.steps.map { it.channel }).containsExactly(
            Libre3BluetoothUuids.HISTORIC_DATA,
            Libre3BluetoothUuids.CLINICAL_DATA,
            Libre3BluetoothUuids.HISTORIC_DATA,
        ).inOrder()
        assertThat(plan.commands.map { it.label }).isEqualTo(plan.steps.map { it.command.label })
    }

    @Test
    fun noPlanContainsAShutdownCommand() {
        val plan = Libre3BackfillPlanner.plan(
            currentLifeCount = 20000,
            newestStoredLifeCount = 19000,
            cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 15000, nextStepMinutes = 640),
        )
        assertThat(plan.commands.map { it.plaintext[0].toInt() }).doesNotContain(0x05)
    }
}
