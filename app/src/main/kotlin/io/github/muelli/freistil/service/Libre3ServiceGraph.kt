// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.service

import android.content.Context
import io.github.muelli.freistil.alarm.Libre3AlarmGraph
import io.github.muelli.freistil.alarm.Libre3AlarmWatcher
import io.github.muelli.freistil.broadcast.Libre3BroadcastSenderAndroid
import io.github.muelli.freistil.broadcast.Libre3BroadcastSettings
import io.github.muelli.freistil.broadcast.Libre3BroadcastWatcher
import io.github.muelli.freistil.health.Libre3HealthMirror
import io.github.muelli.freistil.protocol.Libre3CgmDriver
import io.github.muelli.freistil.protocol.Libre3CgmDriverReal
import io.github.muelli.freistil.protocol.session.Libre3PairingBlocks
import io.github.muelli.freistil.store.Libre3StoreFactory
import io.github.muelli.freistil.widget.Libre3WidgetUpdater
import io.github.muelli.freistil.widget.Libre3WidgetWatcher
import java.util.concurrent.Executors

/** What the service needs. Tests give a fake. */
interface Libre3ServiceGraph {
    fun driver(context: Context): Libre3CgmDriver
    fun storedSensorAddress(context: Context): String?
}

/** The real graph: one driver per process, with the store attached. */
object Libre3AppGraph : Libre3ServiceGraph {

    @Volatile
    private var instance: Libre3CgmDriverReal? = null

    // A driver that was shut down cannot open a session again. Build a new one then.
    override fun driver(context: Context): Libre3CgmDriver = synchronized(this) {
        instance?.takeUnless { it.isShutDown() } ?: build(context).also { instance = it }
    }

    override fun storedSensorAddress(context: Context): String? =
        Libre3StoreFactory.sensorStore(context).loadIdentity()?.bleAddress

    private fun build(context: Context): Libre3CgmDriverReal {
        val appContext = context.applicationContext
        val driver = Libre3CgmDriverReal(
            Libre3PairingBlocks.factory(),
            backfillState = Libre3StoreFactory.backfillState(appContext),
        )
        driver.attach(Libre3AndroidPlatform(appContext))
        driver.addDataWatcher(Libre3StoreFactory.readingsDataWatcher(appContext))
        // The store saves first. The broadcast then reads the row (D71).
        driver.addDataWatcher(
            Libre3BroadcastWatcher(
                Libre3StoreFactory.mirrorSource(appContext),
                Libre3BroadcastSettings(appContext),
                Libre3BroadcastSenderAndroid(appContext),
                Executors.newSingleThreadExecutor(),
            ),
        )
        // Store first. The mirror then reads the row.
        val mirror = Libre3HealthMirror.forApp(appContext)
        driver.addDataWatcher(mirror)
        mirror.start()
        // The store must save the reading first. The widget then reads it from the store.
        driver.addDataWatcher(Libre3WidgetWatcher { Libre3WidgetUpdater.requestUpdate(appContext) })
        // The store saves the reading first. The alarm check then reads it from the store.
        driver.addDataWatcher(Libre3AlarmWatcher { Libre3AlarmGraph.requestCheck(appContext) })
        return driver
    }
}
