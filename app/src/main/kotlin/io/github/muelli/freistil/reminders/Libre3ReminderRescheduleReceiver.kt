// SPDX-License-Identifier: AGPL-3.0-or-later
// Plans the D111 reminders again after a boot, an app update or a clock change.
package io.github.muelli.freistil.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class Libre3ReminderRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESCHEDULE_ACTIONS) return
        // Keeps it alive.
        val pending = goAsync()
        val app = context.applicationContext
        Libre3ReminderGraph.executor.execute {
            try {
                Libre3ReminderGraph.actions.rescheduleAll(app, System.currentTimeMillis())
            } finally {
                // Null in tests.
                pending?.finish()
            }
        }
    }

    private companion object {
        val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
