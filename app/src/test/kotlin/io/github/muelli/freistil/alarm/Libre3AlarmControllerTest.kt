// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29c1, rule 3). Read-only for the implementing worker.
// The controller runs the D79 rules, keeps their state, drives the notifier and plans the next check.
package io.github.muelli.freistil.alarm

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3AlarmControllerTest {

    private val minute = 60_000L
    private val t0 = 1_800_000_000_000L
    private val day = 24 * 60 * minute

    private class MemoryStore : Libre3AlarmStateStore {
        var state = Libre3AlarmState()
        override fun load() = state
        override fun save(state: Libre3AlarmState) { this.state = state }
    }

    private class RecordingNotifier : Libre3AlarmNotifier {
        val calls = mutableListOf<String>()
        override fun show(kind: Libre3AlarmKind, mgdl: Int?, sound: Boolean) { calls += "show $kind $mgdl $sound" }
        override fun clear() { calls += "clear" }
    }

    private var config = Libre3AlarmConfig()
    private var mgdl: Int? = 100
    private var newestAt: Long? = t0
    private var activeSince: Long? = t0 - day
    private val store = MemoryStore()
    private val notifier = RecordingNotifier()
    private val planned = mutableListOf<Long?>()

    private fun controller() = Libre3AlarmController(
        config = { config },
        inputs = { now -> Libre3AlarmInput(now, activeSince, newestAt, mgdl) },
        store = store,
        notifier = notifier,
        timer = { planned += it },
    )

    @Test
    fun aLowReadingShowsAndSoundsTheAlarm() {
        mgdl = 60
        controller().check(t0)
        assertThat(notifier.calls).containsExactly("show LOW 60 true")
        assertThat(store.state.active).isEqualTo(Libre3AlarmKind.LOW)
        // The repeat at 5 minutes comes before the signal loss check at 20 minutes.
        assertThat(planned).containsExactly(t0 + 5 * minute)
    }

    @Test
    fun aNormalReadingClearsAndPlansTheSignalLossCheck() {
        controller().check(t0)
        assertThat(notifier.calls).containsExactly("clear")
        assertThat(planned).containsExactly(t0 + 20 * minute)
    }

    @Test
    fun switchedOffAlarmsClearAndCancelTheTimer() {
        config = config.copy(enabled = false)
        controller().check(t0)
        assertThat(notifier.calls).containsExactly("clear")
        assertThat(planned).containsExactly(null)
    }

    @Test
    fun theStateSurvivesANewController() {
        mgdl = 60
        controller().check(t0)
        controller().check(t0 + minute)
        assertThat(notifier.calls).containsExactly("show LOW 60 true", "show LOW 60 false").inOrder()
    }

    @Test
    fun aSnoozeKeepsTheAlarmShownWithoutSound() {
        mgdl = 60
        val c = controller()
        c.check(t0)
        c.snooze(t0 + minute)
        assertThat(notifier.calls.last()).isEqualTo("show LOW 60 false")
        assertThat(store.state.snoozedUntilMs).isEqualTo(t0 + 31 * minute)
        // The signal loss check (20 minutes after the reading) comes before the snooze end.
        assertThat(planned.last()).isEqualTo(t0 + 20 * minute)
    }

    @Test
    fun aSnoozeWithoutAnAlarmDoesNothing() {
        controller().snooze(t0)
        assertThat(notifier.calls).isEmpty()
        assertThat(store.state).isEqualTo(Libre3AlarmState())
    }

    @Test
    fun signalLossShowsWithoutAValue() {
        newestAt = t0 - 25 * minute
        controller().check(t0)
        assertThat(notifier.calls).containsExactly("show SIGNAL_LOSS null true")
        assertThat(planned).containsExactly(t0 + 5 * minute)
    }

    @Test
    fun withoutARunningSensorThereIsNoTimer() {
        activeSince = null
        controller().check(t0)
        assertThat(notifier.calls).containsExactly("clear")
        assertThat(planned).containsExactly(null)
    }

    @Test
    fun theNextCheckIsAtLeastOneMinuteAhead() {
        // Signal loss is off and the repeat time is already past: the plan never lies in the past.
        val state = Libre3AlarmState(active = Libre3AlarmKind.LOW, lastSoundMs = t0 - 10 * minute)
        val input = Libre3AlarmInput(t0, t0 - day, t0, 60)
        val next = Libre3AlarmController.nextCheckMs(config.copy(signalLossEnabled = false), input, state)
        assertThat(next).isEqualTo(t0 + minute)
    }

    @Test
    fun aSnoozedAlarmIsCheckedAgainWhenTheSnoozeEnds() {
        val state = Libre3AlarmState(
            active = Libre3AlarmKind.HIGH, lastSoundMs = t0, snoozedKind = Libre3AlarmKind.HIGH,
            snoozedUntilMs = t0 + 30 * minute,
        )
        val input = Libre3AlarmInput(t0 + minute, t0 - day, t0 + minute, 250)
        val next = Libre3AlarmController.nextCheckMs(config.copy(signalLossEnabled = false), input, state)
        assertThat(next).isEqualTo(t0 + 30 * minute)
    }
}
