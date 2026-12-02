// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP18, rule 3). Read-only for the implementing worker.
// The updater draws every placed widget and asks for one redraw when the value must hide (RTC alarm,
// no wake-up, no exact-alarm permission). Without a placed widget it does nothing.
package io.github.muelli.freistil.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.Libre3DataWatcher
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.parse.Libre3SensorCondition
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3HomeStateMapper
import java.util.concurrent.Executor
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3WidgetUpdaterTest {

    private companion object {
        const val NOW = 1_800_014_400_000L
        const val MINUTE = 60_000L
    }

    private val context = RuntimeEnvironment.getApplication()
    private val widgets = shadowOf(AppWidgetManager.getInstance(context))
    private val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)

    private var newest: Libre3DisplayReading? = Libre3DisplayReading(NOW - 2 * MINUTE, 123, "Flat")

    private val updater = Libre3WidgetUpdater(
        context = context,
        newest = { newest },
        hasSensor = { true },
        warmup = { Libre3WarmupState(Phase.READY) },
        unit = { Libre3GlucoseUnit.MGDL },
        clock = { NOW },
    )

    private var savedExecutor: Executor? = null

    // Placing a widget makes the provider ask for its own redraw with the real store.
    // That redraw would race with the updater under test, so it is dropped here.
    @Before
    fun dropProviderRedraws() {
        savedExecutor = Libre3WidgetUpdater.executor
        Libre3WidgetUpdater.executor = Executor { }
    }

    @After
    fun restoreExecutor() {
        Libre3WidgetUpdater.executor = savedExecutor!!
    }

    private fun place(): Int = widgets.createWidgets(Libre3WidgetProvider::class.java, R.layout.widget_reading, 1)[0]

    private fun valueOf(id: Int) = widgets.getViewFor(id).findViewById<TextView>(R.id.widget_value).text.toString()

    @Test
    fun everyPlacedWidgetShowsTheNewestReading() {
        val id = place()
        updater.update()
        assertThat(valueOf(id)).isEqualTo("123")
    }

    @Test
    fun aRedrawIsAskedForWhenTheValueMustHide() {
        place()
        updater.update()
        val alarm = alarms.nextScheduledAlarm!!
        assertThat(alarm.type).isEqualTo(AlarmManager.RTC)
        assertThat(alarm.triggerAtTime).isEqualTo(NOW - 2 * MINUTE + Libre3HomeStateMapper.STALE_AFTER_MS)
    }

    @Test
    fun theTimedRedrawGoesToTheWidgetProvider() {
        place()
        updater.update()
        val intent = shadowOf(alarms.nextScheduledAlarm!!.operation).savedIntent
        assertThat(intent.component?.className).isEqualTo(Libre3WidgetProvider::class.java.name)
        assertThat(intent.action).isEqualTo(Libre3WidgetProvider.ACTION_REFRESH)
    }

    @Test
    fun aHiddenValueNeedsNoAlarm() {
        newest = Libre3DisplayReading(NOW - 7 * MINUTE, 123, "Flat")
        val id = place()
        updater.update()
        assertThat(valueOf(id)).isEqualTo("---")
        assertThat(alarms.scheduledAlarms).isEmpty()
    }

    @Test
    fun withoutAPlacedWidgetNothingIsScheduled() {
        updater.update()
        assertThat(alarms.scheduledAlarms).isEmpty()
    }

    @Test
    fun theProviderIsDeclaredForWidgetUpdates() {
        val receivers = context.packageManager.queryBroadcastReceivers(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(context.packageName),
            0,
        )
        assertThat(receivers.map { it.activityInfo.name }).contains(Libre3WidgetProvider::class.java.name)
    }

    @Test
    fun aNewRealtimeReadingAsksForARedraw() {
        var asked = 0
        val watcher: Libre3DataWatcher = Libre3WidgetWatcher { asked++ }
        val identity = Libre3SensorIdentity(
            serialNumber = "3RRC989AQQ", bleAddress = "AA:BB:CC:DD:EE:FF", blePin = byteArrayOf(1, 2, 3, 4),
            receiverId = 7, generation = 1, warmupMinutes = 60, wearDurationMinutes = 20160,
            activatedAtMs = 1_700_000_000_000L,
        )
        val reading = Libre3GlucoseReading(
            lifeCount = 100, glucoseMgdl = 120, uncappedGlucoseMgdl = 120, rateOfChangeMgdlPerMinute = 0.5,
            trend = Libre3Trend.STABLE, sensorCondition = Libre3SensorCondition.OK, dataQualityGood = true,
            actionable = true, trendAndStatusByte = 0x0B,
        )
        watcher.onRealtime(identity, reading)
        assertThat(asked).isEqualTo(1)
    }
}
