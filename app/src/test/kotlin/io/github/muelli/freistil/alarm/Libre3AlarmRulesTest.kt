// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29a, rule 3). Read-only for the implementing worker.
// D79: low, high, urgent low and signal loss. Repeat until snoozed. Urgent low snoozes 5 min at most.
package io.github.muelli.freistil.alarm

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3AlarmRulesTest {

    private val minute = 60_000L
    private val t0 = 1_800_000_000_000L
    private val config = Libre3AlarmConfig()

    /** A running sensor (started 1 day before [now]) with one reading of [mgdl], [ageMin] minutes old. */
    private fun input(now: Long, mgdl: Int?, ageMin: Long = 0, activeSince: Long? = t0 - 24 * 60 * minute) =
        Libre3AlarmInput(
            nowMs = now,
            sensorActiveSinceMs = activeSince,
            newestTimeMs = mgdl?.let { now - ageMin * minute },
            newestMgdl = mgdl,
        )

    private fun kindFor(mgdl: Int, cfg: Libre3AlarmConfig = config): Libre3AlarmKind? =
        Libre3AlarmRules.evaluate(cfg, input(t0, mgdl), Libre3AlarmState()).state.active

    @Test
    fun defaultsAreTheChosenOnes() {
        assertThat(config.enabled).isTrue()
        assertThat(config.urgentLowMgdl).isEqualTo(55)
        assertThat(config.lowEnabled).isTrue()
        assertThat(config.lowMgdl).isEqualTo(70)
        assertThat(config.highEnabled).isTrue()
        assertThat(config.highMgdl).isEqualTo(180)
        assertThat(config.signalLossEnabled).isTrue()
        assertThat(config.signalLossMinutes).isEqualTo(20)
        assertThat(config.repeatMinutes).isEqualTo(5)
        assertThat(config.snoozeMinutes).isEqualTo(30)
        assertThat(Libre3AlarmRules.URGENT_SNOOZE_MAX_MINUTES).isEqualTo(5)
    }

    @Test
    fun thresholdsAreStrict() {
        assertThat(kindFor(54)).isEqualTo(Libre3AlarmKind.URGENT_LOW)
        assertThat(kindFor(55)).isEqualTo(Libre3AlarmKind.LOW)
        assertThat(kindFor(69)).isEqualTo(Libre3AlarmKind.LOW)
        assertThat(kindFor(70)).isNull()
        assertThat(kindFor(180)).isNull()
        assertThat(kindFor(181)).isEqualTo(Libre3AlarmKind.HIGH)
    }

    @Test
    fun urgentLowStaysOnWhenLowIsOff() {
        val cfg = config.copy(lowEnabled = false, highEnabled = false)
        assertThat(kindFor(60, cfg)).isNull()
        assertThat(kindFor(300, cfg)).isNull()
        assertThat(kindFor(50, cfg)).isEqualTo(Libre3AlarmKind.URGENT_LOW)
    }

    @Test
    fun switchedOffAlarmsGiveNothing() {
        val d = Libre3AlarmRules.evaluate(config.copy(enabled = false), input(t0, 40), Libre3AlarmState())
        assertThat(d.sound).isFalse()
        assertThat(d.state).isEqualTo(Libre3AlarmState())
    }

    @Test
    fun withoutARunningSensorThereIsNoAlarm() {
        val d = Libre3AlarmRules.evaluate(config, input(t0, 40, activeSince = null), Libre3AlarmState())
        assertThat(d.sound).isFalse()
        assertThat(d.state.active).isNull()
    }

    @Test
    fun anAlarmSoundsAndRepeatsAfterTheRepeatTime() {
        val first = Libre3AlarmRules.evaluate(config, input(t0, 60), Libre3AlarmState())
        assertThat(first.sound).isTrue()
        assertThat(first.state.active).isEqualTo(Libre3AlarmKind.LOW)
        val oneLater = Libre3AlarmRules.evaluate(config, input(t0 + minute, 61), first.state)
        assertThat(oneLater.sound).isFalse()
        assertThat(oneLater.state.active).isEqualTo(Libre3AlarmKind.LOW)
        val fiveLater = Libre3AlarmRules.evaluate(config, input(t0 + 5 * minute, 62), oneLater.state)
        assertThat(fiveLater.sound).isTrue()
    }

    @Test
    fun aStaleReadingGivesNoGlucoseAlarm() {
        // Older than the 6 minutes after which the screen hides the value, but not yet signal loss.
        val d = Libre3AlarmRules.evaluate(config, input(t0, 40, ageMin = 7), Libre3AlarmState())
        assertThat(d.state.active).isNull()
        assertThat(d.sound).isFalse()
    }

    @Test
    fun signalLossStartsAfterTheSetMinutes() {
        assertThat(Libre3AlarmRules.evaluate(config, input(t0, 100, ageMin = 19), Libre3AlarmState()).state.active)
            .isNull()
        val d = Libre3AlarmRules.evaluate(config, input(t0, 100, ageMin = 20), Libre3AlarmState())
        assertThat(d.state.active).isEqualTo(Libre3AlarmKind.SIGNAL_LOSS)
        assertThat(d.sound).isTrue()
        val off = config.copy(signalLossEnabled = false)
        assertThat(Libre3AlarmRules.evaluate(off, input(t0, 100, ageMin = 30), Libre3AlarmState()).state.active)
            .isNull()
    }

    @Test
    fun signalLossCountsFromTheSensorStartWhenThatIsNewer() {
        // No reading yet: the time counts from the end of the warm-up.
        val none = Libre3AlarmInput(t0, sensorActiveSinceMs = t0 - 5 * minute, newestTimeMs = null, newestMgdl = null)
        assertThat(Libre3AlarmRules.evaluate(config, none, Libre3AlarmState()).state.active).isNull()
        val long = none.copy(sensorActiveSinceMs = t0 - 25 * minute)
        assertThat(Libre3AlarmRules.evaluate(config, long, Libre3AlarmState()).state.active)
            .isEqualTo(Libre3AlarmKind.SIGNAL_LOSS)
        // A reading of an older sensor does not count against a new one.
        val old = Libre3AlarmInput(t0, t0 - 5 * minute, newestTimeMs = t0 - 3 * 60 * minute, newestMgdl = 100)
        assertThat(Libre3AlarmRules.evaluate(config, old, Libre3AlarmState()).state.active).isNull()
    }

    @Test
    fun aSnoozeSilencesTheSameAlarmUntilItEnds() {
        val first = Libre3AlarmRules.evaluate(config, input(t0, 60), Libre3AlarmState())
        val snoozed = Libre3AlarmRules.snooze(config, first.state, t0 + minute)
        assertThat(snoozed.snoozedKind).isEqualTo(Libre3AlarmKind.LOW)
        assertThat(snoozed.snoozedUntilMs).isEqualTo(t0 + 31 * minute)
        val during = Libre3AlarmRules.evaluate(config, input(t0 + 20 * minute, 60), snoozed)
        assertThat(during.sound).isFalse()
        assertThat(during.state.active).isEqualTo(Libre3AlarmKind.LOW)
        val after = Libre3AlarmRules.evaluate(config, input(t0 + 31 * minute, 60), during.state)
        assertThat(after.sound).isTrue()
    }

    @Test
    fun urgentLowSnoozesFiveMinutesAtMost() {
        val first = Libre3AlarmRules.evaluate(config, input(t0, 45), Libre3AlarmState())
        assertThat(first.state.active).isEqualTo(Libre3AlarmKind.URGENT_LOW)
        val snoozed = Libre3AlarmRules.snooze(config, first.state, t0)
        assertThat(snoozed.snoozedUntilMs).isEqualTo(t0 + 5 * minute)
        assertThat(Libre3AlarmRules.evaluate(config, input(t0 + 5 * minute, 45), snoozed).sound).isTrue()
    }

    @Test
    fun theEndOfAnEpisodeDropsItsSnooze() {
        val first = Libre3AlarmRules.evaluate(config, input(t0, 60), Libre3AlarmState())
        val snoozed = Libre3AlarmRules.snooze(config, first.state, t0)
        val normal = Libre3AlarmRules.evaluate(config, input(t0 + 2 * minute, 100), snoozed)
        assertThat(normal.state).isEqualTo(Libre3AlarmState())
        assertThat(normal.sound).isFalse()
        val again = Libre3AlarmRules.evaluate(config, input(t0 + 4 * minute, 60), normal.state)
        assertThat(again.sound).isTrue()
    }

    @Test
    fun aSnoozedLowThatFallsToUrgentSoundsAtOnce() {
        val first = Libre3AlarmRules.evaluate(config, input(t0, 60), Libre3AlarmState())
        val snoozed = Libre3AlarmRules.snooze(config, first.state, t0)
        val urgent = Libre3AlarmRules.evaluate(config, input(t0 + minute, 50), snoozed)
        assertThat(urgent.state.active).isEqualTo(Libre3AlarmKind.URGENT_LOW)
        assertThat(urgent.sound).isTrue()
    }

    @Test
    fun aSnoozeWithoutAnAlarmChangesNothing() {
        assertThat(Libre3AlarmRules.snooze(config, Libre3AlarmState(), t0)).isEqualTo(Libre3AlarmState())
    }
}
