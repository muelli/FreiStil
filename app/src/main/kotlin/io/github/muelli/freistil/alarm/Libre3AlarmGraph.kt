// SPDX-License-Identifier: AGPL-3.0-or-later
// Builds the D79 alarm controller once per process. Tests replace the actions and the executor.
package io.github.muelli.freistil.alarm

import android.content.Context
import io.github.muelli.freistil.settings.Libre3Settings
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.store.Libre3StoreFactory
import io.github.muelli.freistil.ui.Libre3SensorLife
import java.util.concurrent.Executor
import java.util.concurrent.Executors

object Libre3AlarmGraph {

    interface Actions {
        fun check(context: Context, nowMs: Long)
        fun snooze(context: Context, nowMs: Long)
    }

    private val realActions = object : Actions {
        // Reminder errors must not stop the alarm check.
        override fun check(context: Context, nowMs: Long) {
            controller(context).check(nowMs)
            try {
                sensorEndReminder(context).check(nowMs)
            } catch (e: Exception) {
                Libre3Log.w("Sensor end reminder failed")
            }
        }

        override fun snooze(context: Context, nowMs: Long) = controller(context).snooze(nowMs)
    }

    // One thread runs the checks. The receiver and the data watcher share it.
    private fun defaultExecutor(): Executor = Executors.newSingleThreadExecutor()

    @Volatile
    var actions: Actions = realActions

    @Volatile
    var executor: Executor = defaultExecutor()

    private var instance: Libre3AlarmController? = null

    /** Runs a check on the executor. Call it after the reading is in the store. */
    fun requestCheck(context: Context) {
        val app = context.applicationContext
        executor.execute { actions.check(app, System.currentTimeMillis()) }
    }

    @Synchronized
    fun controller(context: Context): Libre3AlarmController =
        instance ?: build(context.applicationContext).also { instance = it }

    private var sensorEnd: Libre3SensorEndReminder? = null

    @Synchronized
    private fun sensorEndReminder(context: Context): Libre3SensorEndReminder =
        sensorEnd ?: buildSensorEnd(context.applicationContext).also { sensorEnd = it }

    private fun buildSensorEnd(app: Context): Libre3SensorEndReminder {
        val notifier = Libre3SensorEndNotifierAndroid(app)
        return Libre3SensorEndReminder(
            endsAt = {
                Libre3StoreFactory.sensorStore(app).loadIdentity()?.let {
                    Libre3SensorLife.endsAtMs(it.activatedAtMs, it.wearDurationMinutes)
                }
            },
            store = Libre3SensorEndPrefsStore(app),
            notify = notifier::show,
        )
    }

    private fun build(app: Context): Libre3AlarmController = Libre3AlarmController(
        config = { Libre3AlarmSettings(app).config },
        inputs = Libre3AlarmStoreInputs(Libre3StoreFactory.readingsReader(app)) {
            Libre3StoreFactory.sensorStore(app).loadIdentity()?.let {
                Libre3AlarmSensor(it.activatedAtMs, it.warmupMinutes, it.wearDurationMinutes)
            }
        },
        store = Libre3AlarmPrefsStore(app),
        notifier = Libre3AlarmNotifierAndroid(app, { Libre3Settings(app).unit }),
        timer = Libre3AlarmTimerAndroid(app),
    )

    @Synchronized
    fun resetForTests() {
        actions = realActions
        executor = defaultExecutor()
    }
}
