// SPDX-License-Identifier: AGPL-3.0-or-later
// Shows the D79 alarm on two channels. Only urgent low sounds on the alarm stream.
package io.github.muelli.freistil.alarm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit

interface Libre3AlarmSound {
    fun start()
    fun stop()
}

/** Plays the default alarm tone. */
class Libre3AlarmRingtone(context: Context) : Libre3AlarmSound {

    private val app = context.applicationContext
    private var playing: Ringtone? = null

    override fun start() {
        stop()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        // Urgent low uses the alarm stream so it sounds in silent mode.
        // xDrip@bc85cfc:app/src/main/java/com/eveningoutpost/dexdrip/utilitymodels/AlertPlayer.java:792
        val ringtone = RingtoneManager.getRingtone(app, uri) ?: return
        ringtone.audioAttributes = alarmAttributes()
        ringtone.play()
        playing = ringtone
    }

    override fun stop() {
        playing?.stop()
        playing = null
    }

    companion object {
        fun alarmAttributes(): AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}

class Libre3AlarmNotifierAndroid(
    context: Context,
    private val unit: () -> Libre3GlucoseUnit,
    private val sound: Libre3AlarmSound = Libre3AlarmRingtone(context),
) : Libre3AlarmNotifier {

    private val app = context.applicationContext

    init {
        createChannels()
    }

    // The demo flavour removes POST_NOTIFICATIONS and has no alarms (D73). The check is above.
    @SuppressLint("NotificationPermission")
    override fun show(kind: Libre3AlarmKind, mgdl: Int?, sound: Boolean) {
        val urgent = kind == Libre3AlarmKind.URGENT_LOW
        if (notificationsAllowed()) {
            val channel = if (urgent) CHANNEL_URGENT else CHANNEL_GLUCOSE
            notificationManager().notify(NOTIFICATION_ID, notification(channel, kind, mgdl, sound))
        } else {
            Libre3Log.w("Alarm not shown, notifications are not allowed")
        }
        // The urgent sound plays even without a notification. Other kinds follow the phone mode.
        if (urgent && sound) {
            this.sound.start()
        } else {
            this.sound.stop()
        }
    }

    override fun clear() {
        notificationManager().cancel(NOTIFICATION_ID)
        sound.stop()
    }

    private fun createChannels() {
        val urgent = NotificationChannel(
            CHANNEL_URGENT,
            app.getString(R.string.alarm_channel_urgent),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            // The app plays the urgent sound itself. The channel stays silent.
            setSound(null, null)
            enableVibration(true)
            setBypassDnd(true)
        }
        val glucose = NotificationChannel(
            CHANNEL_GLUCOSE,
            app.getString(R.string.alarm_channel_glucose),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { enableVibration(true) }
        notificationManager().createNotificationChannels(listOf(urgent, glucose))
    }

    private fun notification(channel: String, kind: Libre3AlarmKind, mgdl: Int?, sound: Boolean): Notification {
        val open = PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        // The receiver tells the controller to snooze. The action is explicit to this app.
        val snooze = PendingIntent.getBroadcast(
            app,
            0,
            Intent(app, Libre3AlarmReceiver::class.java).setAction(Libre3AlarmReceiver.ACTION_SNOOZE),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(app, channel)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(app.getString(titleFor(kind)))
            .setContentText(textFor(kind, mgdl))
            .setCategory(Notification.CATEGORY_ALARM)
            // A silent update does not alert again. The sound is the alert.
            .setOnlyAlertOnce(!sound)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(app, R.mipmap.ic_launcher),
                    app.getString(R.string.alarm_snooze),
                    snooze,
                ).build(),
            )
            .build()
    }

    private fun titleFor(kind: Libre3AlarmKind): Int = when (kind) {
        Libre3AlarmKind.URGENT_LOW -> R.string.alarm_title_urgent_low
        Libre3AlarmKind.LOW -> R.string.alarm_title_low
        Libre3AlarmKind.HIGH -> R.string.alarm_title_high
        Libre3AlarmKind.SIGNAL_LOSS -> R.string.alarm_title_signal_loss
    }

    // Glucose values stay out of the log. The text only goes to the notification.
    private fun textFor(kind: Libre3AlarmKind, mgdl: Int?): String {
        if (kind == Libre3AlarmKind.SIGNAL_LOSS || mgdl == null) {
            return app.getString(R.string.alarm_text_signal_loss)
        }
        val current = unit()
        val locale = app.resources.configuration.locales[0]
        return "${Libre3GlucoseFormat.format(mgdl, current, locale)} ${Libre3GlucoseFormat.label(current)}"
    }

    private fun notificationManager(): NotificationManager =
        app.getSystemService(NotificationManager::class.java)

    private fun notificationsAllowed(): Boolean = notificationManager().areNotificationsEnabled()

    companion object {
        const val NOTIFICATION_ID = 2
        const val CHANNEL_URGENT = "alarm_urgent"
        const val CHANNEL_GLUCOSE = "alarm_glucose"
    }
}
