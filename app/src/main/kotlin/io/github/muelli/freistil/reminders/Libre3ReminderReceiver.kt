// SPDX-License-Identifier: AGPL-3.0-or-later
// Turns the D111 wake-up of a reminder into a notification and a plan for the next time.
package io.github.muelli.freistil.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class Libre3ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        if (!intent.hasExtra(EXTRA_ID)) return
        val id = intent.getLongExtra(EXTRA_ID, 0L)
        // Keeps it alive.
        val pending = goAsync()
        val app = context.applicationContext
        Libre3ReminderGraph.executor.execute {
            try {
                Libre3ReminderGraph.actions.fired(app, id, System.currentTimeMillis())
            } finally {
                // Null in tests.
                pending?.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "io.github.muelli.freistil.reminders.FIRE"
        const val EXTRA_ID = "id"
    }
}
