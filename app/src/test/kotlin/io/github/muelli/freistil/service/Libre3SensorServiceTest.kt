// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10d2b, rule 3). Read-only for the implementing worker.
// The connectedDevice foreground service: it owns one driver, connects to the stored sensor, shows
// the sensor state in its notification and drops the link (only) when it stops.
package io.github.muelli.freistil.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.Libre3CgmDriver
import io.github.muelli.freistil.protocol.Libre3GlucoseWatcher
import io.github.muelli.freistil.protocol.Libre3Platform
import io.github.muelli.freistil.protocol.Libre3WarmupState
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3SensorServiceTest {

    private class FakeDriver : Libre3CgmDriver {
        val connected = mutableListOf<String>()
        val watchers = mutableListOf<Libre3GlucoseWatcher>()
        var disconnects = 0
        var shutdowns = 0
        override fun attach(platform: Libre3Platform) {}
        override fun addWatcher(watcher: Libre3GlucoseWatcher) { watchers.add(watcher) }
        override fun removeWatcher(watcher: Libre3GlucoseWatcher) { watchers.remove(watcher) }
        override fun connect(deviceAddress: String) { connected.add(deviceAddress) }
        override fun disconnect() { disconnects++ }
        override fun shutdown() { shutdowns++ }
        override fun warmupState() = Libre3WarmupState(Libre3WarmupState.Phase.IDLE)
        override fun isSessionUp() = false
    }

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val driver = FakeDriver()
    private var driversBuilt = 0
    private var address: String? = "AA:BB:CC:DD:EE:FF"
    private val savedGraph = Libre3SensorService.graph

    @Before
    fun installGraph() {
        Libre3SensorService.graph = object : Libre3ServiceGraph {
            override fun driver(context: Context): Libre3CgmDriver {
                driversBuilt++
                return driver
            }
            override fun storedSensorAddress(context: Context): String? = address
        }
    }

    @After
    fun restoreGraph() {
        Libre3SensorService.graph = savedGraph
    }

    private fun start(action: String? = Libre3SensorService.ACTION_START): ServiceController<Libre3SensorService> {
        val intent = Intent(context, Libre3SensorService::class.java).setAction(action)
        return Robolectric.buildService(Libre3SensorService::class.java, intent).create().startCommand(0, 1)
    }

    private fun notificationText(): String? {
        val manager = context.getSystemService(NotificationManager::class.java)
        val notification = shadowOf(manager).getNotification(Libre3SensorService.NOTIFICATION_ID)
            ?: return null
        return notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
    }

    @Test
    fun startGoesToTheForegroundAndConnectsToTheStoredSensor() {
        val controller = start()
        val service = controller.get()
        assertThat(shadowOf(service).lastForegroundNotification).isNotNull()
        assertThat(shadowOf(service).lastForegroundNotificationId).isEqualTo(Libre3SensorService.NOTIFICATION_ID)
        assertThat(driver.connected).containsExactly("AA:BB:CC:DD:EE:FF")
        assertThat(driver.watchers).hasSize(1)
    }

    @Test
    fun aRestartWithoutIntentAlsoConnects() {
        val controller = Robolectric.buildService(Libre3SensorService::class.java, null).create()
        controller.get().onStartCommand(null, 0, 2)
        assertThat(driver.connected).containsExactly("AA:BB:CC:DD:EE:FF")
    }

    @Test
    fun theServiceAsksToBeRestarted() {
        val controller = Robolectric.buildService(Libre3SensorService::class.java).create()
        val result = controller.get().onStartCommand(Intent(Libre3SensorService.ACTION_START), 0, 1)
        assertThat(result).isEqualTo(android.app.Service.START_STICKY)
    }

    @Test
    fun withoutAStoredSensorTheServiceStopsAndConnectsNothing() {
        address = null
        val service = start().get()
        assertThat(driver.connected).isEmpty()
        assertThat(shadowOf(service).isStoppedBySelf).isTrue()
    }

    @Test
    fun aSecondStartUsesTheSameDriver() {
        val controller = start()
        controller.startCommand(0, 2)
        assertThat(driversBuilt).isEqualTo(1)
    }

    @Test
    fun stopShutsTheDriverDownAndEndsTheService() {
        val controller = start()
        val service = controller.get()
        service.onStartCommand(Intent(Libre3SensorService.ACTION_STOP), 0, 2)
        assertThat(driver.shutdowns).isEqualTo(1)
        assertThat(shadowOf(service).isStoppedBySelf).isTrue()
        assertThat(shadowOf(service).isForegroundStopped).isTrue()
    }

    @Test
    fun destroyShutsTheDriverDown() {
        start().destroy()
        assertThat(driver.shutdowns).isAtLeast(1)
    }

    @Test
    fun theNotificationShowsTheSensorState() {
        start()
        val watcher = driver.watchers.single()
        watcher.onWarmup(Libre3WarmupState(Libre3WarmupState.Phase.WARMING))
        assertThat(notificationText()).isEqualTo(context.getString(R.string.sensor_state_warming))
        watcher.onWarmup(Libre3WarmupState(Libre3WarmupState.Phase.READY))
        assertThat(notificationText()).isEqualTo(context.getString(R.string.sensor_state_ready))
        watcher.onWarmup(Libre3WarmupState(Libre3WarmupState.Phase.RECONNECTING))
        assertThat(notificationText()).isEqualTo(context.getString(R.string.sensor_state_reconnecting))
    }

    @Test
    fun everyPhaseHasAText() {
        for (phase in Libre3WarmupState.Phase.entries) {
            assertThat(context.getString(Libre3SensorService.textFor(phase))).isNotEmpty()
        }
    }

    @Test
    fun theNotificationChannelIsQuiet() {
        start()
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(Libre3SensorService.CHANNEL_ID)
        assertThat(channel).isNotNull()
        assertThat(channel.importance).isEqualTo(NotificationManager.IMPORTANCE_LOW)
        assertThat(channel.name.toString()).isEqualTo(context.getString(R.string.notification_channel_sensor))
    }

    @Test
    fun theStartAndStopHelpersSendTheirActions() {
        Libre3SensorService.start(context)
        val started = shadowOf(RuntimeEnvironment.getApplication()).nextStartedService
        assertThat(started.component!!.className).isEqualTo(Libre3SensorService::class.java.name)
        assertThat(started.action).isEqualTo(Libre3SensorService.ACTION_START)
        Libre3SensorService.stop(context)
        val stopped = shadowOf(RuntimeEnvironment.getApplication()).nextStartedService
        assertThat(stopped.action).isEqualTo(Libre3SensorService.ACTION_STOP)
    }

    @Test
    fun theManifestDeclaresAPrivateConnectedDeviceService() {
        val info = context.packageManager.getServiceInfo(ComponentName(context, Libre3SensorService::class.java), 0)
        assertThat(info.exported).isFalse()
        assertThat(info.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE).isNotEqualTo(0)
    }

    @Test
    fun theManifestAsksForTheNeededPermissionsAndNoInternet() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty().toList()
        assertThat(permissions).containsAtLeast(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.FOREGROUND_SERVICE,
            Manifest.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.NFC,
        )
        assertThat(permissions).doesNotContain(Manifest.permission.INTERNET)
    }
}
