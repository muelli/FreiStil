// SPDX-License-Identifier: AGPL-3.0-or-later
// Plans the D111 wake-up of a reminder. Each reminder has its own intent, so they do not replace each other.
package io.github.muelli.freistil.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri

class Libre3ReminderAlarmsAndroid(context: Context) : Libre3ReminderAlarms {

    private val app = context.applicationContext

    override fun set(id: Long, atMs: Long) {
        val alarms = app.getSystemService(AlarmManager::class.java)
        // Inexact if exact alarms are denied.
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, fireIntent(id))
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, fireIntent(id))
        }
    }

    override fun cancel(id: Long) {
        app.getSystemService(AlarmManager::class.java).cancel(fireIntent(id))
    }

    // The data Uri keeps the intent of each id apart.
    private fun fireIntent(id: Long): PendingIntent = PendingIntent.getBroadcast(
        app,
        id.toInt(),
        Intent(app, Libre3ReminderReceiver::class.java)
            .setAction(Libre3ReminderReceiver.ACTION_FIRE)
            .putExtra(Libre3ReminderReceiver.EXTRA_ID, id)
            .setData(Uri.fromParts(DATA_SCHEME, id.toString(), null)),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val DATA_SCHEME = "freistil-reminder"
    }
}
