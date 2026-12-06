// SPDX-License-Identifier: AGPL-3.0-or-later
// Draws every placed widget. Asks for one more redraw when the value must hide.
package io.github.muelli.freistil.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import io.github.muelli.freistil.BuildConfig
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.service.Libre3LiveState
import io.github.muelli.freistil.service.Libre3SensorService
import io.github.muelli.freistil.settings.Libre3Settings
import io.github.muelli.freistil.store.Libre3StoreFactory
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3HomeStateMapper
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executor
import java.util.concurrent.Executors

class Libre3WidgetUpdater(
    private val context: Context,
    private val newest: () -> Libre3DisplayReading?,
    private val hasSensor: () -> Boolean,
    private val warmup: () -> Libre3WarmupState,
    private val unit: () -> Libre3GlucoseUnit,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun update() {
        val manager = AppWidgetManager.getInstance(context)
        val ids = placedWidgetIds(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        // Without a placed widget, no read and no alarm is needed.
        if (ids.isEmpty()) {
            alarms.cancel(refreshIntent())
            return
        }
        val now = clock()
        val reading = newest()
        val locale = Locale.getDefault()
        val home = Libre3HomeStateMapper.map(hasSensor(), warmup(), reading, emptyList(), now, unit(), locale)
        val ui = Libre3WidgetMapper.map(home, reading?.timestampMs, now, locale, TimeZone.getDefault())
        manager.updateAppWidget(ids, Libre3WidgetViews.build(context, ui))

        // Inexact alarm: no wake-up and no new permission. The value hides a little late at most.
        val hideAt = Libre3WidgetMapper.hideAtMs(reading?.timestampMs, now)
        if (hideAt != null) {
            alarms.set(AlarmManager.RTC, hideAt, refreshIntent())
        } else {
            alarms.cancel(refreshIntent())
        }
    }

    private fun refreshIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, Libre3WidgetProvider::class.java).setAction(Libre3WidgetProvider.ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {

        // One thread for all redraws. Room must not run on the main thread.
        // Tests replace it, because a late redraw from the provider races with the test.
        @Volatile
        internal var executor: Executor = Executors.newSingleThreadExecutor()

        fun forApp(context: Context): Libre3WidgetUpdater {
            val app = context.applicationContext
            return Libre3WidgetUpdater(
                context = app,
                newest = { Libre3StoreFactory.readingsReader(app).newest() },
                // D73: the demo always has a sensor. It shows generated readings.
                hasSensor = { BuildConfig.DEMO || Libre3SensorService.graph.storedSensorAddress(app) != null },
                warmup = { Libre3LiveState.warmup.value },
                unit = { Libre3Settings(app).unit },
            )
        }

        fun requestUpdate(context: Context) {
            val app = context.applicationContext
            // Skip the thread when no widget is placed. A late redraw would race with other work.
            if (placedWidgetIds(app).isEmpty()) return
            executor.execute { forApp(app).update() }
        }

        private fun placedWidgetIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, Libre3WidgetProvider::class.java))
    }
}
