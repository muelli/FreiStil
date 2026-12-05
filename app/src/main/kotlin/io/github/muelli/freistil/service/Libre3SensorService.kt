// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.annotation.StringRes
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.alarm.Libre3AlarmGraph
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.Libre3CgmDriver
import io.github.muelli.freistil.protocol.Libre3GlucoseSample
import io.github.muelli.freistil.protocol.Libre3GlucoseWatcher
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.widget.Libre3WidgetUpdater

/**
 * Keeps the sensor link alive while the app is closed.
 *
 * It owns one driver. It shows the sensor phase in an ongoing notification.
 */
class Libre3SensorService : Service() {

    private var driver: Libre3CgmDriver? = null

    private val watcher = object : Libre3GlucoseWatcher {
        // The demo flavour removes POST_NOTIFICATIONS and never starts this service (D73).
        @SuppressLint("NotificationPermission")
        override fun onWarmup(state: Libre3WarmupState) {
            Libre3LiveState.warmup.value = state
            Libre3WidgetUpdater.requestUpdate(applicationContext)
            notificationManager().notify(NOTIFICATION_ID, notification(getString(textFor(state.phase))))
        }

        override fun onGlucose(sample: Libre3GlucoseSample) {}
        override fun onSession(up: Boolean, reason: String?) {}
        override fun onError(message: String, fatal: Boolean) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val name = getString(R.string.notification_channel_sensor)
        val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_LOW)
        notificationManager().createNotificationChannel(channel)
    }

    // The demo flavour removes this service from its manifest and never starts it (D73).
    @SuppressLint("ForegroundServiceType")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            driver?.shutdown()
            Libre3LiveState.warmup.value = Libre3WarmupState(Libre3WarmupState.Phase.IDLE)
            Libre3WidgetUpdater.requestUpdate(applicationContext)
            driver = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        // Plans the next alarm check after a restart of the service.
        Libre3AlarmGraph.requestCheck(applicationContext)
        startForeground(
            NOTIFICATION_ID,
            notification(getString(textFor(Libre3WarmupState.Phase.IDLE))),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        val address = graph.storedSensorAddress(this)
        if (address == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (driver == null) {
            val created = graph.driver(this)
            created.addWatcher(watcher)
            driver = created
        }
        driver?.connect(address)
        return START_STICKY
    }

    override fun onDestroy() {
        driver?.shutdown()
        Libre3LiveState.warmup.value = Libre3WarmupState(Libre3WarmupState.Phase.IDLE)
        Libre3WidgetUpdater.requestUpdate(applicationContext)
        driver = null
        super.onDestroy()
    }

    private fun notificationManager(): NotificationManager =
        getSystemService(NotificationManager::class.java)

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }

    companion object {
        const val ACTION_START = "io.github.muelli.freistil.action.START"
        const val ACTION_STOP = "io.github.muelli.freistil.action.STOP"
        const val CHANNEL_ID = "sensor"
        const val NOTIFICATION_ID = 1

        @Volatile
        var graph: Libre3ServiceGraph = Libre3AppGraph

        fun start(context: Context) {
            context.startForegroundService(
                Intent(context, Libre3SensorService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, Libre3SensorService::class.java).setAction(ACTION_STOP),
            )
        }

        @StringRes
        fun textFor(phase: Libre3WarmupState.Phase): Int = when (phase) {
            Libre3WarmupState.Phase.IDLE -> R.string.sensor_state_idle
            Libre3WarmupState.Phase.PAIRING -> R.string.sensor_state_pairing
            Libre3WarmupState.Phase.CONNECTING -> R.string.sensor_state_connecting
            Libre3WarmupState.Phase.RECONNECTING -> R.string.sensor_state_reconnecting
            Libre3WarmupState.Phase.WARMING -> R.string.sensor_state_warming
            Libre3WarmupState.Phase.READY -> R.string.sensor_state_ready
            Libre3WarmupState.Phase.FAILED -> R.string.sensor_state_failed
        }
    }
}
