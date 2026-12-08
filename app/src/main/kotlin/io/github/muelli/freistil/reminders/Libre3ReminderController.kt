// SPDX-License-Identifier: AGPL-3.0-or-later
// Plans the reminders (D111). A wake-up shows the reminder and plans its next time.
package io.github.muelli.freistil.reminders

import io.github.muelli.freistil.store.reminders.Libre3Reminder
import io.github.muelli.freistil.store.reminders.Libre3ReminderSchedule
import io.github.muelli.freistil.store.reminders.Libre3RemindersStore
import java.time.ZoneId

class Libre3ReminderController(
    private val store: Libre3RemindersStore,
    private val alarms: Libre3ReminderAlarms,
    private val zone: () -> ZoneId,
    private val show: (Libre3Reminder) -> Unit,
) {

    /** Plans every stored reminder again. Disabled reminders lose their plan. */
    fun rescheduleAll(nowMs: Long) {
        for (r in store.all()) schedule(r.id, nowMs)
    }

    /** Replaces the plan of reminder [id]. A missing or disabled reminder has no plan. */
    fun schedule(id: Long, nowMs: Long) {
        alarms.cancel(id)
        val r = store.get(id) ?: return
        val atMs = Libre3ReminderSchedule.nextFireMs(r, nowMs, zone()) ?: return
        alarms.set(id, atMs)
    }

    /** Handles the wake-up of reminder [id]. */
    fun fired(id: Long, nowMs: Long) {
        val r = store.get(id)
        if (r == null || !r.enabled) {
            alarms.cancel(id)
            return
        }
        show(r)
        // Once: stop it.
        if (r.days.isEmpty()) {
            store.update(r.copy(enabled = false))
            alarms.cancel(id)
        } else {
            schedule(id, nowMs)
        }
    }
}
