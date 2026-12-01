// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.backfill

import io.github.muelli.freistil.protocol.control.Libre3PatchControlCommand
import io.github.muelli.freistil.protocol.gatt.Libre3BluetoothUuids

/** Where the next session continues. [oldestRequestedLifeCount] is the oldest life count asked for so far. */
data class Libre3BackfillCursor(val oldestRequestedLifeCount: Int, val nextStepMinutes: Int)

/** Plans the backfill commands of one session. Each session fills the gap, then goes one step further back. */
object Libre3BackfillPlanner {
    // LibreCRKit@a86b92f:Apps/LibreCR/Sources/NFCActivationView.swift:1973
    const val OVERLAP_MINUTES = 10
    // D44
    const val FIRST_WINDOW_MINUTES = 10

    /** One command and the channel on which its answer arrives. */
    data class Step(val command: Libre3PatchControlCommand, val channel: String)

    data class Plan(val steps: List<Step>, val cursor: Libre3BackfillCursor) {
        val commands: List<Libre3PatchControlCommand> get() = steps.map { it.command }
    }

    /** Builds the steps for this session from the current life count, the newest stored life count and the cursor. */
    fun plan(currentLifeCount: Int, newestStoredLifeCount: Int?, cursor: Libre3BackfillCursor?): Plan {
        val recentStart = if (newestStoredLifeCount != null) {
            maxOf(0, newestStoredLifeCount - OVERLAP_MINUTES)
        } else {
            maxOf(0, currentLifeCount - FIRST_WINDOW_MINUTES)
        }
        val steps = mutableListOf(
            Step(Libre3PatchControlCommand.historicalBackfillFrom(recentStart), Libre3BluetoothUuids.HISTORIC_DATA),
            Step(Libre3PatchControlCommand.clinicalBackfillFrom(recentStart), Libre3BluetoothUuids.CLINICAL_DATA),
        )
        if (cursor == null) {
            return Plan(steps, Libre3BackfillCursor(recentStart, FIRST_WINDOW_MINUTES))
        }
        val base = minOf(cursor.oldestRequestedLifeCount, recentStart)
        if (base == 0) {
            // Minute 0 was already requested. Nothing older is left to ask for.
            return Plan(steps, cursor.copy(oldestRequestedLifeCount = 0))
        }
        val ext = maxOf(0, base - cursor.nextStepMinutes)
        steps.add(Step(Libre3PatchControlCommand.historicalBackfillFrom(ext), Libre3BluetoothUuids.HISTORIC_DATA))
        // 65536 is the number of values of the 16-bit life count.
        val nextStep = minOf(cursor.nextStepMinutes * 2, 65536)
        return Plan(steps, Libre3BackfillCursor(ext, nextStep))
    }
}
