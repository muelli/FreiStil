// SPDX-License-Identifier: AGPL-3.0-or-later
// Shows a reminder. It uses its own channel, so the alarm and sensor settings do not apply.
package io.github.muelli.freistil.reminders

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.R
import io.github.muelli.freistil.store.reminders.Libre3Reminder

class Libre3ReminderNotifierAndroid(context: Context) {

    private val app = context.applicationContext

    init {
        createChannel()
    }

    // No permission, no reminder.
    @SuppressLint("NotificationPermission")
    fun show(r: Libre3Reminder) {
        if (!notificationManager().areNotificationsEnabled()) return
        notificationManager().notify(notificationId(r.id), notification(r))
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL,
            app.getString(R.string.reminders_channel),
            NotificationManager.IMPORTANCE_HIGH,
        )
        notificationManager().createNotificationChannel(channel)
    }

    private fun notification(r: Libre3Reminder): Notification {
        val open = PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        // The label is user text. It never goes to the log.
        val title = r.label.ifBlank { app.getString(R.string.reminder_default_title) }
        return Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
    }

    private fun notificationManager(): NotificationManager =
        app.getSystemService(NotificationManager::class.java)

    companion object {
        const val CHANNEL = "reminders"

        // The app uses ids 1 to 3. Reminders start at 1000.
        fun notificationId(id: Long): Int = 1000 + id.toInt()
    }
}
