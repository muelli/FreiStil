// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29c2, rule 3). Read-only for the implementing worker.
// The next check wakes the phone even when the service is gone, so signal loss can still sound (D79).
package io.github.muelli.freistil.alarm

import android.app.AlarmManager
import android.content.Context
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3AlarmTimerTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val alarms get() = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val at = 1_800_000_000_000L

    @Test
    fun anExactWakeUpIsPlannedWhenAllowed() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        Libre3AlarmTimerAndroid(context).scheduleAt(at)
        val planned = alarms.scheduledAlarms.single()
        assertThat(planned.type).isEqualTo(AlarmManager.RTC_WAKEUP)
        assertThat(planned.triggerAtTime).isEqualTo(at)
        assertThat(planned.allowWhileIdle).isTrue()
        assertThat(planned.windowLengthMs).isEqualTo(ShadowAlarmManager.WINDOW_EXACT)
    }

    @Test
    fun anInexactWakeUpIsPlannedWhenExactIsNotAllowed() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        Libre3AlarmTimerAndroid(context).scheduleAt(at)
        val planned = alarms.scheduledAlarms.single()
        assertThat(planned.triggerAtTime).isEqualTo(at)
        assertThat(planned.allowWhileIdle).isTrue()
    }

    @Test
    fun aNewPlanReplacesTheOldOne() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val timer = Libre3AlarmTimerAndroid(context)
        timer.scheduleAt(at)
        timer.scheduleAt(at + 60_000L)
        assertThat(alarms.scheduledAlarms.map { it.triggerAtTime }).containsExactly(at + 60_000L)
    }

    @Test
    fun nullCancelsThePlan() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val timer = Libre3AlarmTimerAndroid(context)
        timer.scheduleAt(at)
        timer.scheduleAt(null)
        assertThat(alarms.scheduledAlarms).isEmpty()
    }

    @Test
    fun theWakeUpGoesToTheAlarmReceiver() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        Libre3AlarmTimerAndroid(context).scheduleAt(at)
        val intent = shadowOf(alarms.scheduledAlarms.single().operation).savedIntent
        assertThat(intent.component?.className).isEqualTo(Libre3AlarmReceiver::class.java.name)
        assertThat(intent.action).isEqualTo(Libre3AlarmReceiver.ACTION_CHECK)
    }
}
