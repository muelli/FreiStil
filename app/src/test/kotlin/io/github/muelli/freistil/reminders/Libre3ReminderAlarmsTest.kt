// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP47b, rule 3). Read-only for the implementing worker.
// D111: each enabled reminder has one exact wake-up. It fires a notification and plans the next time.
// A once reminder disables itself. Boot, an app update and a clock change plan all reminders again.
package io.github.muelli.freistil.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.reminders.Libre3Reminder
import io.github.muelli.freistil.store.reminders.Libre3RemindersStore
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Executor
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3ReminderAlarmsTest {

    private companion object {
        val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")
        val EVERY_DAY: Set<DayOfWeek> = DayOfWeek.entries.toSet()

        fun ms(utc: String) = Instant.parse(utc).toEpochMilli()

        // Friday 2027-01-15, 07:00 in Berlin.
        val NOW = ms("2027-01-15T06:00:00Z")
    }

    private class FakeStore : Libre3RemindersStore {
        val rows = linkedMapOf<Long, Libre3Reminder>()
        private var next = 1L
        override fun add(reminder: Libre3Reminder): Long {
            val id = next++
            rows[id] = reminder.copy(id = id)
            return id
        }
        override fun update(reminder: Libre3Reminder) { rows[reminder.id] = reminder }
        override fun delete(id: Long) { rows.remove(id) }
        override fun get(id: Long) = rows[id]
        override fun all() = rows.values.sortedWith(compareBy({ it.minuteOfDay }, { it.id }))
    }

    private class FakeAlarms : Libre3ReminderAlarms {
        val planned = linkedMapOf<Long, Long>()
        override fun set(id: Long, atMs: Long) { planned[id] = atMs }
        override fun cancel(id: Long) { planned.remove(id) }
    }

    private val store = FakeStore()
    private val alarms = FakeAlarms()
    private val shown = mutableListOf<Libre3Reminder>()
    private val controller = Libre3ReminderController(store, alarms, { BERLIN }) { shown += it }

    private fun add(minute: Int, days: Set<DayOfWeek> = EVERY_DAY, enabled: Boolean = true) =
        store.add(Libre3Reminder(0L, "Basal", minute, days, enabled))

    // Controller.

    @Test
    fun rescheduleAllPlansEachEnabledReminder() {
        val eight = add(8 * 60)
        val off = add(9 * 60, enabled = false)
        alarms.planned[off] = 1L
        controller.rescheduleAll(NOW)
        assertThat(alarms.planned).containsExactly(eight, ms("2027-01-15T07:00:00Z"))
    }

    @Test
    fun scheduleReplacesTheOldPlanOfThatReminder() {
        val id = add(8 * 60)
        controller.rescheduleAll(NOW)
        store.update(store.get(id)!!.copy(minuteOfDay = 10 * 60))
        controller.schedule(id, NOW)
        assertThat(alarms.planned).containsExactly(id, ms("2027-01-15T09:00:00Z"))
    }

    @Test
    fun scheduleOfADisabledOrDeletedReminderCancelsIt() {
        val id = add(8 * 60)
        controller.rescheduleAll(NOW)
        store.update(store.get(id)!!.copy(enabled = false))
        controller.schedule(id, NOW)
        assertThat(alarms.planned).isEmpty()
        alarms.planned[id] = 1L
        store.delete(id)
        controller.schedule(id, NOW)
        assertThat(alarms.planned).isEmpty()
    }

    @Test
    fun aRepeatedReminderShowsAndPlansTheNextDay() {
        val id = add(8 * 60)
        controller.fired(id, ms("2027-01-15T07:00:00Z"))
        assertThat(shown.map { it.id }).containsExactly(id)
        assertThat(alarms.planned).containsExactly(id, ms("2027-01-16T07:00:00Z"))
        assertThat(store.get(id)!!.enabled).isTrue()
    }

    @Test
    fun aOnceReminderShowsAndDisablesItself() {
        val id = add(8 * 60, days = emptySet())
        alarms.planned[id] = ms("2027-01-15T07:00:00Z")
        controller.fired(id, ms("2027-01-15T07:00:00Z"))
        assertThat(shown.map { it.id }).containsExactly(id)
        assertThat(store.get(id)!!.enabled).isFalse()
        assertThat(alarms.planned).isEmpty()
    }

    @Test
    fun aWakeUpForADisabledOrDeletedReminderShowsNothing() {
        val off = add(8 * 60, enabled = false)
        controller.fired(off, NOW)
        controller.fired(99L, NOW)
        assertThat(shown).isEmpty()
        assertThat(alarms.planned).isEmpty()
    }

    // Android wake-ups.

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val alarmManager get() = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val at = ms("2027-01-15T07:00:00Z")

    @Test
    fun anExactWakeUpWhenAllowed() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        Libre3ReminderAlarmsAndroid(context).set(5L, at)
        val planned = alarmManager.scheduledAlarms.single()
        assertThat(planned.type).isEqualTo(AlarmManager.RTC_WAKEUP)
        assertThat(planned.triggerAtTime).isEqualTo(at)
        assertThat(planned.allowWhileIdle).isTrue()
        assertThat(planned.windowLengthMs).isEqualTo(ShadowAlarmManager.WINDOW_EXACT)
    }

    @Test
    fun anInexactWakeUpWhenExactIsNotAllowed() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        Libre3ReminderAlarmsAndroid(context).set(5L, at)
        val planned = alarmManager.scheduledAlarms.single()
        assertThat(planned.triggerAtTime).isEqualTo(at)
        assertThat(planned.allowWhileIdle).isTrue()
    }

    @Test
    fun eachReminderHasItsOwnWakeUp() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val android = Libre3ReminderAlarmsAndroid(context)
        android.set(5L, at)
        android.set(6L, at + 60_000L)
        android.set(5L, at + 120_000L)
        assertThat(alarmManager.scheduledAlarms.map { it.triggerAtTime }).containsExactly(at + 60_000L, at + 120_000L)
        android.cancel(6L)
        assertThat(alarmManager.scheduledAlarms.map { it.triggerAtTime }).containsExactly(at + 120_000L)
    }

    @Test
    fun theWakeUpGoesToTheReminderReceiverWithTheId() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        Libre3ReminderAlarmsAndroid(context).set(5L, at)
        val intent = shadowOf(alarmManager.scheduledAlarms.single().operation).savedIntent
        assertThat(intent.component?.className).isEqualTo(Libre3ReminderReceiver::class.java.name)
        assertThat(intent.action).isEqualTo(Libre3ReminderReceiver.ACTION_FIRE)
        assertThat(intent.getLongExtra(Libre3ReminderReceiver.EXTRA_ID, -1L)).isEqualTo(5L)
    }

    // Receivers.

    private val fired = mutableListOf<Long>()
    private var reschedules = 0

    private fun fakeGraph() {
        Libre3ReminderGraph.executor = Executor { it.run() }
        Libre3ReminderGraph.actions = object : Libre3ReminderGraph.Actions {
            override fun fired(context: Context, id: Long, nowMs: Long) { fired += id }
            override fun rescheduleAll(context: Context, nowMs: Long) { reschedules++ }
        }
    }

    @After
    fun reset() = Libre3ReminderGraph.resetForTests()

    @Test
    fun theReceiverHandsTheIdToTheController() {
        fakeGraph()
        val intent = Intent(Libre3ReminderReceiver.ACTION_FIRE).putExtra(Libre3ReminderReceiver.EXTRA_ID, 7L)
        Libre3ReminderReceiver().onReceive(context, intent)
        Libre3ReminderReceiver().onReceive(context, Intent("something.else"))
        assertThat(fired).containsExactly(7L)
    }

    @Test
    fun bootUpdateAndClockChangesPlanEverythingAgain() {
        fakeGraph()
        val actions = listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
        for (action in actions) Libre3ReminderRescheduleReceiver().onReceive(context, Intent(action))
        Libre3ReminderRescheduleReceiver().onReceive(context, Intent("something.else"))
        assertThat(reschedules).isEqualTo(actions.size)
    }

    @Test
    fun theManifestDeclaresTheReceiversAndThePermission() {
        val pm = context.packageManager
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertThat(info.requestedPermissions!!.toList()).contains(Manifest.permission.RECEIVE_BOOT_COMPLETED)
        for (action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) {
            val found = pm.queryBroadcastReceivers(Intent(action).setPackage(context.packageName), 0)
            assertThat(found.map { it.activityInfo.name }).contains(Libre3ReminderRescheduleReceiver::class.java.name)
        }
        val fire = Intent(context, Libre3ReminderReceiver::class.java)
        val receiver = pm.queryBroadcastReceivers(fire, 0).single().activityInfo
        assertThat(receiver.exported).isFalse()
    }

    // Notification.

    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    private fun posted(id: Long): Notification =
        shadowOf(notifications).getNotification(Libre3ReminderNotifierAndroid.notificationId(id))!!

    @Test
    fun theChannelExists() {
        Libre3ReminderNotifierAndroid(context)
        val channel = notifications.getNotificationChannel(Libre3ReminderNotifierAndroid.CHANNEL)!!
        assertThat(channel.importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        assertThat(channel.name.toString()).isEqualTo("Reminders")
    }

    @Test
    fun theNotificationShowsTheLabel() {
        Libre3ReminderNotifierAndroid(context).show(Libre3Reminder(4L, "Basal", 480, EVERY_DAY, true))
        assertThat(posted(4L).extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Basal")
        assertThat(posted(4L).channelId).isEqualTo(Libre3ReminderNotifierAndroid.CHANNEL)
        assertThat(posted(4L).category).isEqualTo(Notification.CATEGORY_REMINDER)
        assertThat(posted(4L).contentIntent).isNotNull()
    }

    @Test
    fun anEmptyLabelShowsADefaultTitle() {
        Libre3ReminderNotifierAndroid(context).show(Libre3Reminder(4L, "", 480, EVERY_DAY, true))
        assertThat(posted(4L).extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Reminder")
    }

    @Test
    fun eachReminderHasItsOwnNotification() {
        val n = Libre3ReminderNotifierAndroid(context)
        n.show(Libre3Reminder(4L, "Basal", 480, EVERY_DAY, true))
        n.show(Libre3Reminder(5L, "Pen", 480, EVERY_DAY, true))
        assertThat(posted(4L).extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Basal")
        assertThat(posted(5L).extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Pen")
    }
}
