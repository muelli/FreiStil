// SPDX-License-Identifier: AGPL-3.0-or-later
// Alarm rules of D79 (human decision). Pure logic, no Android types.
package io.github.muelli.freistil.alarm

import io.github.muelli.freistil.ui.Libre3HomeStateMapper

enum class Libre3AlarmKind { URGENT_LOW, LOW, HIGH, SIGNAL_LOSS }

data class Libre3AlarmConfig(
    val enabled: Boolean = true,
    val urgentLowMgdl: Int = 55,
    val lowEnabled: Boolean = true,
    val lowMgdl: Int = 70,
    val highEnabled: Boolean = true,
    val highMgdl: Int = 180,
    val signalLossEnabled: Boolean = true,
    val signalLossMinutes: Int = 20,
    val repeatMinutes: Int = 5,
    val snoozeMinutes: Int = 30,
)

/** [sensorActiveSinceMs] is null when no sensor runs (none, warm-up, ended). */
data class Libre3AlarmInput(
    val nowMs: Long,
    val sensorActiveSinceMs: Long?,
    val newestTimeMs: Long?,
    val newestMgdl: Int?,
)

data class Libre3AlarmState(
    val active: Libre3AlarmKind? = null,
    val lastSoundMs: Long = 0L,
    val snoozedKind: Libre3AlarmKind? = null,
    val snoozedUntilMs: Long = 0L,
)

data class Libre3AlarmDecision(val state: Libre3AlarmState, val sound: Boolean)

object Libre3AlarmRules {
    const val URGENT_SNOOZE_MAX_MINUTES = 5

    fun evaluate(config: Libre3AlarmConfig, input: Libre3AlarmInput, state: Libre3AlarmState): Libre3AlarmDecision {
        val activeSince = input.sensorActiveSinceMs
        if (!config.enabled || activeSince == null) return Libre3AlarmDecision(Libre3AlarmState(), false)

        // A reading older than the sensor start does not count.
        val lastSeen = maxOf(input.newestTimeMs ?: activeSince, activeSince)
        val age = input.nowMs - lastSeen
        val kind = kindOf(config, input, age) ?: return Libre3AlarmDecision(Libre3AlarmState(), false)

        // A snooze stays only for the same kind. It ends with the episode.
        val snoozed = state.snoozedKind == kind && input.nowMs < state.snoozedUntilMs
        val repeatDue = input.nowMs - state.lastSoundMs >= config.repeatMinutes * 60_000L
        val sound = !snoozed && (kind != state.active || repeatDue)
        val sameKind = state.snoozedKind == kind
        val next = Libre3AlarmState(
            active = kind,
            lastSoundMs = if (sound) input.nowMs else state.lastSoundMs,
            snoozedKind = if (sameKind) state.snoozedKind else null,
            snoozedUntilMs = if (sameKind) state.snoozedUntilMs else 0L,
        )
        return Libre3AlarmDecision(next, sound)
    }

    fun snooze(config: Libre3AlarmConfig, state: Libre3AlarmState, nowMs: Long): Libre3AlarmState {
        val active = state.active ?: return state
        // The urgent low snooze has a fixed maximum. It is shorter than other snoozes.
        val minutes = if (active == Libre3AlarmKind.URGENT_LOW) {
            minOf(config.snoozeMinutes, URGENT_SNOOZE_MAX_MINUTES)
        } else {
            config.snoozeMinutes
        }
        return state.copy(snoozedKind = active, snoozedUntilMs = nowMs + minutes * 60_000L)
    }

    private fun kindOf(config: Libre3AlarmConfig, input: Libre3AlarmInput, age: Long): Libre3AlarmKind? {
        // Signal loss needs no fresh reading. It starts from the last seen time.
        if (age >= config.signalLossMinutes * 60_000L) {
            return Libre3AlarmKind.SIGNAL_LOSS.takeIf { config.signalLossEnabled }
        }
        val newestTime = input.newestTimeMs ?: return null
        val mgdl = input.newestMgdl ?: return null
        // Only a fresh value can raise a glucose alarm. A stale value is hidden.
        if (input.nowMs - newestTime >= Libre3HomeStateMapper.STALE_AFTER_MS) return null
        return when {
            mgdl < config.urgentLowMgdl -> Libre3AlarmKind.URGENT_LOW
            config.lowEnabled && mgdl < config.lowMgdl -> Libre3AlarmKind.LOW
            config.highEnabled && mgdl > config.highMgdl -> Libre3AlarmKind.HIGH
            else -> null
        }
    }
}
