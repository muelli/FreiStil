// SPDX-License-Identifier: AGPL-3.0-or-later
// Turns the D79 wake-up into a check, and the notification button into a snooze.
package io.github.muelli.freistil.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class Libre3AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_CHECK && action != ACTION_SNOOZE) return
        // The work runs off the main thread. The pending result keeps the process alive until then.
        val pending = goAsync()
        val app = context.applicationContext
        Libre3AlarmGraph.executor.execute {
            try {
                val now = System.currentTimeMillis()
                if (action == ACTION_SNOOZE) {
                    Libre3AlarmGraph.actions.snooze(app, now)
                } else {
                    Libre3AlarmGraph.actions.check(app, now)
                }
            } finally {
                // goAsync can return null in tests.
                pending?.finish()
            }
        }
    }

    companion object {
        const val ACTION_CHECK = "io.github.muelli.freistil.alarm.CHECK"
        const val ACTION_SNOOZE = "io.github.muelli.freistil.alarm.SNOOZE"
    }
}
