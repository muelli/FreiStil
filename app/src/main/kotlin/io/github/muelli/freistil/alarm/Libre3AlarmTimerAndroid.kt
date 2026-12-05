// SPDX-License-Identifier: AGPL-3.0-or-later
// Plans the next D79 alarm check as a wake-up. It works even when the service is gone.
package io.github.muelli.freistil.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

class Libre3AlarmTimerAndroid(context: Context) : Libre3AlarmTimer {

    private val app = context.applicationContext

    override fun scheduleAt(atMs: Long?) {
        val alarms = app.getSystemService(AlarmManager::class.java)
        if (atMs == null) {
            alarms.cancel(checkIntent())
            return
        }
        // Inexact when exact alarms are not allowed. The check then runs a little late.
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, checkIntent())
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, checkIntent())
        }
    }

    private fun checkIntent(): PendingIntent = PendingIntent.getBroadcast(
        app,
        0,
        Intent(app, Libre3AlarmReceiver::class.java).setAction(Libre3AlarmReceiver.ACTION_CHECK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
