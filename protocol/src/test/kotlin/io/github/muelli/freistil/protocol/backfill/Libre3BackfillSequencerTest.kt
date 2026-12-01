// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10b, rule 3). Read-only for the implementing worker.
// Timings and sequence numbers 1 and 2 as in LibreCRKit@a86b92f:Apps/LibreCR/Sources/NFCActivationView.swift:
// 1619-1633 (historical) and 1662-1677 (clinical). Number 3 and on continue the count (D45, to verify in WP14).
package io.github.muelli.freistil.protocol.backfill

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.gatt.Libre3BluetoothUuids
import org.junit.jupiter.api.Test

class Libre3BackfillSequencerTest {

    private val historic = Libre3BluetoothUuids.HISTORIC_DATA
    private val clinical = Libre3BluetoothUuids.CLINICAL_DATA
    private val glucose = Libre3BluetoothUuids.GLUCOSE_DATA

    private fun laterPlan() = Libre3BackfillPlanner.plan(
        currentLifeCount = 1100,
        newestStoredLifeCount = 1080,
        cursor = Libre3BackfillCursor(oldestRequestedLifeCount = 990, nextStepMinutes = 10),
    )

    private fun firstPlan() = Libre3BackfillPlanner.plan(currentLifeCount = 1000, newestStoredLifeCount = null, cursor = null)

    @Test
    fun theTimingsAreTheReferenceOnes() {
        assertThat(Libre3BackfillSequencer.HISTORICAL_FIRST_SESSION)
            .isEqualTo(Libre3BackfillSequencer.Timing(firstActivityMs = 12_000, quietMs = 3_000, maxMs = 90_000))
        assertThat(Libre3BackfillSequencer.HISTORICAL)
            .isEqualTo(Libre3BackfillSequencer.Timing(firstActivityMs = 8_000, quietMs = 2_000, maxMs = 12_000))
        assertThat(Libre3BackfillSequencer.CLINICAL)
            .isEqualTo(Libre3BackfillSequencer.Timing(firstActivityMs = 8_000, quietMs = 3_000, maxMs = 30_000))
    }

    @Test
    fun startSendsTheFirstCommandWithSequenceOne() {
        val plan = laterPlan()
        val sequencer = Libre3BackfillSequencer(plan, firstSession = false)
        val send = sequencer.start(nowMs = 0)!!
        assertThat(send.sequence).isEqualTo(1)
        assertThat(send.command.label).isEqualTo(plan.commands[0].label)
        assertThat(sequencer.isDone).isFalse()
    }

    @Test
    fun startTwiceSendsNothingMore() {
        val sequencer = Libre3BackfillSequencer(laterPlan(), firstSession = false)
        sequencer.start(0)
        assertThat(sequencer.start(10)).isNull()
    }

    @Test
    fun noAnswerWithinTheFirstActivityTimeMovesOn() {
        val plan = laterPlan()
        val sequencer = Libre3BackfillSequencer(plan, firstSession = false)
        sequencer.start(0)
        assertThat(sequencer.onTick(7_999)).isNull()
        val next = sequencer.onTick(8_000)!!
        assertThat(next.sequence).isEqualTo(2)
        assertThat(next.command.label).isEqualTo(plan.commands[1].label)
    }

    @Test
    fun theFirstSessionWaitsLongerForTheFirstHistoricalAnswer() {
        val sequencer = Libre3BackfillSequencer(firstPlan(), firstSession = true)
        sequencer.start(0)
        assertThat(sequencer.onTick(11_999)).isNull()
        assertThat(sequencer.onTick(12_000)!!.sequence).isEqualTo(2)
    }

    @Test
    fun answersKeepTheStepOpenUntilTheyGoQuiet() {
        val sequencer = Libre3BackfillSequencer(laterPlan(), firstSession = false)
        sequencer.start(0)
        assertThat(sequencer.onMessage(historic, 1_000)).isNull()
        assertThat(sequencer.onMessage(historic, 2_500)).isNull()
        assertThat(sequencer.onTick(4_499)).isNull()
        assertThat(sequencer.onTick(4_500)!!.sequence).isEqualTo(2)
    }

    @Test
    fun messagesOnOtherChannelsDoNotKeepTheStepOpen() {
        val sequencer = Libre3BackfillSequencer(laterPlan(), firstSession = false)
        sequencer.start(0)
        assertThat(sequencer.onMessage(glucose, 1_000)).isNull()
        assertThat(sequencer.onMessage(clinical, 7_000)).isNull()
        assertThat(sequencer.onTick(8_000)!!.sequence).isEqualTo(2)
    }

    @Test
    fun aStepEndsAtItsMaximumEvenWhenAnswersKeepComing() {
        val sequencer = Libre3BackfillSequencer(laterPlan(), firstSession = false)
        sequencer.start(0)
        var t = 0L
        var sent: Libre3BackfillSequencer.Send? = null
        while (t < 12_000) {
            t += 500
            sent = sequencer.onMessage(historic, t) ?: sequencer.onTick(t)
            if (sent != null) break
        }
        assertThat(t).isEqualTo(12_000)
        assertThat(sent!!.sequence).isEqualTo(2)
    }

    @Test
    fun theClinicalStepUsesItsOwnTimingAndChannel() {
        val plan = laterPlan()
        val sequencer = Libre3BackfillSequencer(plan, firstSession = false)
        sequencer.start(0)
        sequencer.onTick(8_000)
        // Clinical sent at 8 000. A historic answer does not keep it open.
        assertThat(sequencer.onMessage(historic, 9_000)).isNull()
        assertThat(sequencer.onMessage(clinical, 10_000)).isNull()
        assertThat(sequencer.onTick(12_999)).isNull()
        val third = sequencer.onTick(13_000)!!
        assertThat(third.sequence).isEqualTo(3)
        assertThat(third.command.label).isEqualTo(plan.commands[2].label)
    }

    @Test
    fun theSequenceCountsOnePerCommandAndTheSequencerEnds() {
        val sequencer = Libre3BackfillSequencer(laterPlan(), firstSession = false)
        val sequences = mutableListOf(sequencer.start(0)!!.sequence)
        var t = 0L
        while (!sequencer.isDone && t < 1_000_000) {
            t += 1_000
            sequencer.onTick(t)?.let { sequences.add(it.sequence) }
        }
        assertThat(sequences).containsExactly(1, 2, 3).inOrder()
        assertThat(sequencer.isDone).isTrue()
        assertThat(sequencer.onTick(t + 100_000)).isNull()
    }

    @Test
    fun aFailedWriteEndsTheBackfillForThisSession() {
        val sequencer = Libre3BackfillSequencer(laterPlan(), firstSession = false)
        sequencer.start(0)
        sequencer.onWriteFailed()
        assertThat(sequencer.isDone).isTrue()
        assertThat(sequencer.onTick(100_000)).isNull()
        assertThat(sequencer.msUntilNextDeadline(100_000)).isNull()
    }

    @Test
    fun theNextDeadlineTellsTheReaderHowLongItMayWait() {
        val sequencer = Libre3BackfillSequencer(laterPlan(), firstSession = false)
        assertThat(sequencer.msUntilNextDeadline(0)).isNull()
        sequencer.start(0)
        assertThat(sequencer.msUntilNextDeadline(0)).isEqualTo(8_000)
        sequencer.onMessage(historic, 1_000)
        // Quiet ends at 3 000, before the maximum at 12 000.
        assertThat(sequencer.msUntilNextDeadline(1_000)).isEqualTo(2_000)
        assertThat(sequencer.msUntilNextDeadline(5_000)).isEqualTo(0)
    }

    @Test
    fun anEmptyPlanIsDoneAtOnce() {
        val empty = Libre3BackfillPlanner.Plan(steps = emptyList(), cursor = Libre3BackfillCursor(0, 10))
        val sequencer = Libre3BackfillSequencer(empty, firstSession = false)
        assertThat(sequencer.start(0)).isNull()
        assertThat(sequencer.isDone).isTrue()
    }
}
