// SPDX-License-Identifier: AGPL-3.0-or-later
// Builds the D111 reminder controller once per process. Tests replace the actions and the executor.
package io.github.muelli.freistil.reminders

import android.content.Context
import io.github.muelli.freistil.store.Libre3StoreFactory
import java.time.ZoneId
import java.util.concurrent.Executor
import java.util.concurrent.Executors

object Libre3ReminderGraph {

    interface Actions {
        fun fired(context: Context, id: Long, nowMs: Long)
        fun rescheduleAll(context: Context, nowMs: Long)
    }

    private val realActions = object : Actions {
        override fun fired(context: Context, id: Long, nowMs: Long) =
            controller(context).fired(id, nowMs)

        override fun rescheduleAll(context: Context, nowMs: Long) =
            controller(context).rescheduleAll(nowMs)
    }

    // One thread runs the store calls. Room forbids the main thread.
    private fun defaultExecutor(): Executor = Executors.newSingleThreadExecutor()

    @Volatile
    var actions: Actions = realActions

    @Volatile
    var executor: Executor = defaultExecutor()

    private var instance: Libre3ReminderController? = null

    /** Plans every stored reminder on the executor. Call it at app start. */
    fun requestRescheduleAll(context: Context) {
        val app = context.applicationContext
        executor.execute { actions.rescheduleAll(app, System.currentTimeMillis()) }
    }

    @Synchronized
    fun controller(context: Context): Libre3ReminderController =
        instance ?: build(context.applicationContext).also { instance = it }

    private fun build(app: Context): Libre3ReminderController = Libre3ReminderController(
        store = Libre3StoreFactory.remindersStore(app),
        alarms = Libre3ReminderAlarmsAndroid(app),
        zone = { ZoneId.systemDefault() },
        show = Libre3ReminderNotifierAndroid(app)::show,
    )

    @Synchronized
    fun resetForTests() {
        actions = realActions
        executor = defaultExecutor()
    }
}
