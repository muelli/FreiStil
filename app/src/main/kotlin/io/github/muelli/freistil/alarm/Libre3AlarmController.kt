// SPDX-License-Identifier: AGPL-3.0-or-later
// Alarm controller of D79: runs the rules, keeps their state and plans the next check.
package io.github.muelli.freistil.alarm

import io.github.muelli.freistil.protocol.Libre3Log

interface Libre3AlarmNotifier {
    /** Shows the alarm. [sound] false stops any sound that plays now. */
    fun show(kind: Libre3AlarmKind, mgdl: Int?, sound: Boolean)
    fun clear()
}

/** Plans the next check at [atMs]. Null cancels the plan. */
fun interface Libre3AlarmTimer { fun scheduleAt(atMs: Long?) }

interface Libre3AlarmStateStore {
    fun load(): Libre3AlarmState
    fun save(state: Libre3AlarmState)
}

fun interface Libre3AlarmInputSource { fun read(nowMs: Long): Libre3AlarmInput }

class Libre3AlarmController(
    private val config: () -> Libre3AlarmConfig,
    private val inputs: Libre3AlarmInputSource,
    private val store: Libre3AlarmStateStore,
    private val notifier: Libre3AlarmNotifier,
    private val timer: Libre3AlarmTimer,
) {

    @Synchronized
    fun check(nowMs: Long) {
        val cfg = config()
        val input = inputs.read(nowMs)
        // The state is read once. The same copy gives the change for the log.
        val old = store.load()
        val decision = Libre3AlarmRules.evaluate(cfg, input, old)
        store.save(decision.state)
        logChange(old.active, decision.state.active)
        val active = decision.state.active
        if (active == null) {
            notifier.clear()
        } else {
            notifier.show(active, mgdlFor(active, input), decision.sound)
        }
        timer.scheduleAt(nextCheckMs(cfg, input, decision.state))
    }

    @Synchronized
    fun snooze(nowMs: Long) {
        val old = store.load()
        if (old.active == null) return
        val cfg = config()
        val state = Libre3AlarmRules.snooze(cfg, old, nowMs)
        store.save(state)
        val input = inputs.read(nowMs)
        val active = state.active ?: return
        Libre3Log.i("Alarm snoozed $active")
        notifier.show(active, mgdlFor(active, input), false)
        timer.scheduleAt(nextCheckMs(cfg, input, state))
    }

    companion object {
        private const val MINUTE_MS = 60_000L
        private const val MIN_CHECK_DELAY_MS = MINUTE_MS

        /** Next check time. Signal loss and the repeat are the candidates. Never in the past. */
        fun nextCheckMs(config: Libre3AlarmConfig, input: Libre3AlarmInput, state: Libre3AlarmState): Long? {
            val activeSince = input.sensorActiveSinceMs
            if (!config.enabled || activeSince == null) return null
            val candidates = mutableListOf<Long>()
            // Signal loss is checked from the last seen time. It is not planned while it shows.
            if (config.signalLossEnabled && state.active != Libre3AlarmKind.SIGNAL_LOSS) {
                val lastSeen = maxOf(input.newestTimeMs ?: activeSince, activeSince)
                candidates += lastSeen + config.signalLossMinutes * MINUTE_MS
            }
            val active = state.active
            if (active != null) {
                // A running snooze of the same kind keeps the alarm quiet until it ends.
                val repeat = state.lastSoundMs + config.repeatMinutes * MINUTE_MS
                val snoozed = state.snoozedKind == active && state.snoozedUntilMs > input.nowMs
                candidates += if (snoozed) maxOf(repeat, state.snoozedUntilMs) else repeat
            }
            val next = candidates.minOrNull() ?: return null
            return maxOf(next, input.nowMs + MIN_CHECK_DELAY_MS)
        }

    }

    // The signal loss alarm has no glucose value. Glucose values never reach the log.
    private fun mgdlFor(kind: Libre3AlarmKind, input: Libre3AlarmInput): Int? =
        if (kind == Libre3AlarmKind.SIGNAL_LOSS) null else input.newestMgdl

    private fun logChange(before: Libre3AlarmKind?, after: Libre3AlarmKind?) {
        if (before == after) return
        if (after == null) Libre3Log.i("Alarm ended") else Libre3Log.i("Alarm started $after")
    }
}
