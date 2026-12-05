// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29c2, rule 3). Read-only for the implementing worker.
// D79: urgent low has its own channel and plays its sound on the alarm stream; the others follow the phone mode.
package io.github.muelli.freistil.alarm

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3AlarmNotifierTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    private class FakeSound : Libre3AlarmSound {
        var starts = 0
        var stops = 0
        override fun start() { starts++ }
        override fun stop() { stops++ }
    }

    private val sound = FakeSound()
    private var unit = Libre3GlucoseUnit.MGDL

    private fun notifier() = Libre3AlarmNotifierAndroid(context, unit = { unit }, sound = sound)

    private fun posted(): Notification =
        shadowOf(manager).getNotification(Libre3AlarmNotifierAndroid.NOTIFICATION_ID)!!

    @Test
    fun theTwoChannelsExist() {
        notifier()
        val urgent = manager.getNotificationChannel(Libre3AlarmNotifierAndroid.CHANNEL_URGENT)!!
        val glucose = manager.getNotificationChannel(Libre3AlarmNotifierAndroid.CHANNEL_GLUCOSE)!!
        assertThat(urgent.importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        // The app plays the urgent sound itself on the alarm stream. The channel has no sound.
        assertThat(urgent.sound).isNull()
        assertThat(glucose.importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        assertThat(glucose.sound).isNotNull()
    }

    @Test
    fun theUrgentSoundUsesTheAlarmStream() {
        assertThat(Libre3AlarmRingtone.alarmAttributes().usage).isEqualTo(AudioAttributes.USAGE_ALARM)
    }

    @Test
    fun aLowAlarmShowsTheValueAndASnoozeButton() {
        notifier().show(Libre3AlarmKind.LOW, 60, sound = true)
        val n = posted()
        assertThat(n.channelId).isEqualTo(Libre3AlarmNotifierAndroid.CHANNEL_GLUCOSE)
        assertThat(n.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Low glucose")
        assertThat(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()).isEqualTo("60 mg/dL")
        assertThat(n.category).isEqualTo(Notification.CATEGORY_ALARM)
        assertThat(n.actions.map { it.title.toString() }).containsExactly("Snooze")
        assertThat(n.contentIntent).isNotNull()
        assertThat(sound.starts).isEqualTo(0)
    }

    @Test
    fun theValueFollowsTheUnit() {
        unit = Libre3GlucoseUnit.MMOL
        notifier().show(Libre3AlarmKind.HIGH, 250, sound = true)
        assertThat(posted().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("High glucose")
        assertThat(posted().extras.getCharSequence(Notification.EXTRA_TEXT).toString()).isEqualTo("13.9 mmol/L")
    }

    @Test
    fun urgentLowUsesItsChannelAndPlaysTheSound() {
        val n = notifier()
        n.show(Libre3AlarmKind.URGENT_LOW, 50, sound = true)
        assertThat(posted().channelId).isEqualTo(Libre3AlarmNotifierAndroid.CHANNEL_URGENT)
        assertThat(posted().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Urgent low")
        assertThat(sound.starts).isEqualTo(1)
        n.show(Libre3AlarmKind.URGENT_LOW, 50, sound = false)
        assertThat(sound.starts).isEqualTo(1)
        assertThat(sound.stops).isAtLeast(1)
    }

    @Test
    fun signalLossHasNoValue() {
        notifier().show(Libre3AlarmKind.SIGNAL_LOSS, null, sound = true)
        assertThat(posted().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("No sensor signal")
        assertThat(posted().extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            .isEqualTo("No new reading from the sensor.")
    }

    @Test
    fun aSilentUpdateDoesNotAlertAgain() {
        val n = notifier()
        n.show(Libre3AlarmKind.LOW, 60, sound = true)
        n.show(Libre3AlarmKind.LOW, 61, sound = false)
        assertThat(posted().flags and Notification.FLAG_ONLY_ALERT_ONCE).isNotEqualTo(0)
    }

    @Test
    fun clearRemovesTheAlarmAndStopsTheSound() {
        val n = notifier()
        n.show(Libre3AlarmKind.URGENT_LOW, 50, sound = true)
        n.clear()
        assertThat(shadowOf(manager).getNotification(Libre3AlarmNotifierAndroid.NOTIFICATION_ID)).isNull()
        assertThat(sound.stops).isAtLeast(1)
    }
}
