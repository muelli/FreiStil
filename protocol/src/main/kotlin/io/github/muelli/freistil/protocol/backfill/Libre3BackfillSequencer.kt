// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.backfill

import io.github.muelli.freistil.protocol.control.Libre3PatchControlCommand
import io.github.muelli.freistil.protocol.gatt.Libre3BluetoothUuids

/**
 * Sends the planned backfill commands one after the other.
 *
 * A step ends when its answers go quiet, when no answer comes, or at its maximum time.
 * The caller feeds in messages and time. The sequencer never sends a shutdown command.
 */
class Libre3BackfillSequencer(plan: Libre3BackfillPlanner.Plan, firstSession: Boolean) {

    data class Timing(val firstActivityMs: Long, val quietMs: Long, val maxMs: Long)

    data class Send(val command: Libre3PatchControlCommand, val sequence: Int)

    private val steps = plan.steps
    private val timingFirstSession = firstSession

    private var started = false
    private var done = steps.isEmpty()
    private var index = -1
    private var sentAtMs = 0L
    private var lastMessageAtMs: Long? = null
    private var nextSequence = 1

    val isDone: Boolean get() = done

    private val isActive: Boolean get() = started && !done

    /** Sends the first step. Returns null when the plan is empty or the sequencer already started. */
    fun start(nowMs: Long): Send? {
        if (started || done) return null
        started = true
        return sendStep(0, nowMs)
    }

    /** Records a message on [channel]. Returns the next send when the current step ends. */
    fun onMessage(channel: String, nowMs: Long): Send? {
        if (!isActive) return null
        if (channel == steps[index].channel) {
            lastMessageAtMs = nowMs
        }
        return onTick(nowMs)
    }

    /** Checks the current step against the time. Returns the next send when the step ends. */
    fun onTick(nowMs: Long): Send? {
        if (!isActive) return null
        if (!isFinished(nowMs)) return null
        val next = index + 1
        if (next >= steps.size) {
            done = true
            return null
        }
        return sendStep(next, nowMs)
    }

    /** Ends the backfill for this session. The sensor is not told to stop. */
    fun onWriteFailed() {
        done = true
    }

    /** Milliseconds until the current step can end. Null when not running. Never below 0. */
    fun msUntilNextDeadline(nowMs: Long): Long? {
        if (!isActive) return null
        val timing = timingOf(steps[index])
        val lastMessage = lastMessageAtMs
        val activityDeadline = if (lastMessage == null) {
            sentAtMs + timing.firstActivityMs
        } else {
            lastMessage + timing.quietMs
        }
        val deadline = minOf(activityDeadline, sentAtMs + timing.maxMs)
        return maxOf(0L, deadline - nowMs)
    }

    private fun sendStep(stepIndex: Int, nowMs: Long): Send {
        index = stepIndex
        sentAtMs = nowMs
        lastMessageAtMs = null
        // Sequence numbers start at 1 and count up by one per command.
        // Same file, lines 1622 and 1665 use 1 and 2.
        return Send(steps[stepIndex].command, nextSequence++)
    }

    private fun isFinished(nowMs: Long): Boolean {
        val timing = timingOf(steps[index])
        if (nowMs >= sentAtMs + timing.maxMs) return true
        val lastMessage = lastMessageAtMs ?: return nowMs >= sentAtMs + timing.firstActivityMs
        return nowMs >= lastMessage + timing.quietMs
    }

    private fun timingOf(step: Libre3BackfillPlanner.Step): Timing = when (step.channel) {
        Libre3BluetoothUuids.CLINICAL_DATA -> CLINICAL
        else -> if (timingFirstSession) HISTORICAL_FIRST_SESSION else HISTORICAL
    }

    companion object {
        // LibreCRKit@a86b92f:Apps/LibreCR/Sources/NFCActivationView.swift:1631-1633 (no saved reading)
        val HISTORICAL_FIRST_SESSION = Timing(12_000, 3_000, 90_000)
        // same file, lines 1631-1633 (saved reading)
        val HISTORICAL = Timing(8_000, 2_000, 12_000)
        // same file, lines 1675-1677
        val CLINICAL = Timing(8_000, 3_000, 30_000)
    }
}
