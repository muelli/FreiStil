// SPDX-License-Identifier: AGPL-3.0-or-later
// Shows the sensor end reminder. It uses its own channel, so the alarm settings do not apply.
package io.github.muelli.freistil.alarm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.R

class Libre3SensorEndNotifierAndroid(context: Context) {

    private val app = context.applicationContext

    init {
        createChannel()
    }

    // No permission, no reminder.
    @SuppressLint("NotificationPermission")
    fun show(index: Int) {
        if (!notificationManager().areNotificationsEnabled()) return
        notificationManager().notify(NOTIFICATION_ID, notification(index))
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL,
            app.getString(R.string.sensor_end_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        notificationManager().createNotificationChannel(channel)
    }

    private fun notification(index: Int): Notification {
        val open = PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val title = when (index) {
            0 -> R.string.sensor_end_title_24h
            1 -> R.string.sensor_end_title_2h
            else -> R.string.sensor_end_title_ended
        }
        val text = if (index >= 2) R.string.sensor_end_text_apply else R.string.sensor_end_text_ready
        return Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(app.getString(title))
            .setContentText(app.getString(text))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
    }

    private fun notificationManager(): NotificationManager =
        app.getSystemService(NotificationManager::class.java)

    companion object {
        const val CHANNEL = "sensor_end"
        const val NOTIFICATION_ID = 3
    }
}
