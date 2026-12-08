// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP40, rule 3). Read-only for the implementing worker.
// Reminders 24 hours and 2 hours before the sensor end, and one at the end. Each shows once per sensor.
// A missed reminder is not shown late when a more urgent one is due: only the most urgent one shows.
package io.github.muelli.freistil.alarm

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3SensorEndReminderTest {

    private companion object {
        const val END = 1_800_000_000_000L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }

    @Test
    fun theLeadTimesAreTheAgreedOnes() {
        assertThat(Libre3SensorEndRules.LEAD_MINUTES).containsExactly(24 * 60, 2 * 60, 0).inOrder()
    }

    @Test
    fun nothingIsDueEarly() {
        assertThat(Libre3SensorEndRules.due(END, END - 24 * HOUR - 1, -1)).isNull()
    }

    @Test
    fun eachReminderIsDueAtItsTime() {
        assertThat(Libre3SensorEndRules.due(END, END - 24 * HOUR, -1)).isEqualTo(0)
        assertThat(Libre3SensorEndRules.due(END, END - 2 * HOUR, 0)).isEqualTo(1)
        assertThat(Libre3SensorEndRules.due(END, END, 1)).isEqualTo(2)
    }

    @Test
    fun aShownReminderIsNotDueAgain() {
        assertThat(Libre3SensorEndRules.due(END, END - 3 * HOUR, 0)).isNull()
        assertThat(Libre3SensorEndRules.due(END, END + 5 * HOUR, 2)).isNull()
    }

    @Test
    fun onlyTheMostUrgentReminderIsDue() {
        assertThat(Libre3SensorEndRules.due(END, END - HOUR, -1)).isEqualTo(1)
        assertThat(Libre3SensorEndRules.due(END, END + HOUR, -1)).isEqualTo(2)
        assertThat(Libre3SensorEndRules.due(END, END + HOUR, 0)).isEqualTo(2)
    }

    private class FakeStore : Libre3SensorEndStore {
        var shown: Libre3SensorEndShown? = null
        override fun load() = shown
        override fun save(shown: Libre3SensorEndShown) { this.shown = shown }
    }

    private val store = FakeStore()
    private val notified = mutableListOf<Int>()
    private var end: Long? = END

    private fun reminder() = Libre3SensorEndReminder({ end }, store) { notified += it }

    @Test
    fun theControllerShowsEachReminderOnce() {
        val r = reminder()
        r.check(END - 25 * HOUR)
        r.check(END - 24 * HOUR)
        r.check(END - 23 * HOUR)
        r.check(END - 2 * HOUR)
        r.check(END - HOUR)
        r.check(END)
        r.check(END + HOUR)
        assertThat(notified).containsExactly(0, 1, 2).inOrder()
        assertThat(store.shown).isEqualTo(Libre3SensorEndShown(END, 2))
    }

    @Test
    fun theStateSurvivesANewController() {
        reminder().check(END - 24 * HOUR)
        reminder().check(END - 23 * HOUR)
        assertThat(notified).containsExactly(0)
    }

    @Test
    fun aNewSensorStartsAgain() {
        store.shown = Libre3SensorEndShown(END - 15 * 24 * HOUR, 2)
        reminder().check(END - 24 * HOUR)
        assertThat(notified).containsExactly(0)
        assertThat(store.shown).isEqualTo(Libre3SensorEndShown(END, 0))
    }

    @Test
    fun anUnknownEndShowsNothing() {
        end = null
        reminder().check(END)
        assertThat(notified).isEmpty()
        assertThat(store.shown).isNull()
    }

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    private fun posted(): Notification =
        shadowOf(manager).getNotification(Libre3SensorEndNotifierAndroid.NOTIFICATION_ID)!!

    @Test
    fun theChannelExists() {
        Libre3SensorEndNotifierAndroid(context)
        val channel = manager.getNotificationChannel(Libre3SensorEndNotifierAndroid.CHANNEL)!!
        assertThat(channel.importance).isEqualTo(NotificationManager.IMPORTANCE_DEFAULT)
        assertThat(channel.name.toString()).isEqualTo("Sensor end")
    }

    @Test
    fun theNotificationTexts() {
        val n = Libre3SensorEndNotifierAndroid(context)
        n.show(0)
        assertThat(posted().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Sensor ends in 24 hours")
        assertThat(posted().extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            .isEqualTo("Have a new sensor ready.")
        n.show(1)
        assertThat(posted().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Sensor ends in 2 hours")
        n.show(2)
        assertThat(posted().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Sensor has ended")
        assertThat(posted().extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            .isEqualTo("Apply and scan a new sensor.")
        assertThat(posted().channelId).isEqualTo(Libre3SensorEndNotifierAndroid.CHANNEL)
        assertThat(posted().contentIntent).isNotNull()
    }

    @Test
    fun thePrefsStoreKeepsTheState() {
        val a = Libre3SensorEndPrefsStore(context)
        assertThat(a.load()).isNull()
        a.save(Libre3SensorEndShown(END, 1))
        assertThat(Libre3SensorEndPrefsStore(context).load()).isEqualTo(Libre3SensorEndShown(END, 1))
    }
}
