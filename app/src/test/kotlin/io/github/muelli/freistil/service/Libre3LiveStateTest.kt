// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12d1, rule 3). Read-only for the implementing worker.
// The service publishes the sensor phase for the screen; it falls back to IDLE when the service stops.
package io.github.muelli.freistil.service

import android.content.Context
import android.content.Intent
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3CgmDriver
import io.github.muelli.freistil.protocol.Libre3GlucoseWatcher
import io.github.muelli.freistil.protocol.Libre3Platform
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3LiveStateTest {

    private class FakeDriver : Libre3CgmDriver {
        val watchers = mutableListOf<Libre3GlucoseWatcher>()
        override fun attach(platform: Libre3Platform) {}
        override fun addWatcher(watcher: Libre3GlucoseWatcher) { watchers.add(watcher) }
        override fun removeWatcher(watcher: Libre3GlucoseWatcher) { watchers.remove(watcher) }
        override fun connect(deviceAddress: String) {}
        override fun disconnect() {}
        override fun shutdown() {}
        override fun warmupState() = Libre3WarmupState(Phase.IDLE)
        override fun isSessionUp() = false
    }

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val driver = FakeDriver()
    private val savedGraph = Libre3SensorService.graph

    @Before
    fun installGraph() {
        Libre3LiveState.warmup.value = Libre3WarmupState(Phase.IDLE)
        Libre3SensorService.graph = object : Libre3ServiceGraph {
            override fun driver(context: Context): Libre3CgmDriver = driver
            override fun storedSensorAddress(context: Context): String = "AA:BB:CC:DD:EE:FF"
        }
    }

    @After
    fun restoreGraph() {
        Libre3SensorService.graph = savedGraph
    }

    private fun start(action: String = Libre3SensorService.ACTION_START): ServiceController<Libre3SensorService> {
        val intent = Intent(context, Libre3SensorService::class.java).setAction(action)
        return Robolectric.buildService(Libre3SensorService::class.java, intent).create().startCommand(0, 1)
    }

    @Test
    fun theStartValueIsIdle() {
        assertThat(Libre3LiveState.warmup.value.phase).isEqualTo(Phase.IDLE)
    }

    @Test
    fun aPhaseFromTheDriverIsPublished() {
        start()
        val warming = Libre3WarmupState(Phase.WARMING, remainingMs = 600_000L)
        driver.watchers.single().onWarmup(warming)
        assertThat(Libre3LiveState.warmup.value).isEqualTo(warming)
    }

    @Test
    fun stopSetsIdleAgain() {
        val controller = start()
        driver.watchers.single().onWarmup(Libre3WarmupState(Phase.READY))
        controller.withIntent(Intent(context, Libre3SensorService::class.java).setAction(Libre3SensorService.ACTION_STOP))
            .startCommand(0, 2)
        assertThat(Libre3LiveState.warmup.value.phase).isEqualTo(Phase.IDLE)
    }

    @Test
    fun destroySetsIdleAgain() {
        val controller = start()
        driver.watchers.single().onWarmup(Libre3WarmupState(Phase.READY))
        controller.destroy()
        assertThat(Libre3LiveState.warmup.value.phase).isEqualTo(Phase.IDLE)
    }
}
