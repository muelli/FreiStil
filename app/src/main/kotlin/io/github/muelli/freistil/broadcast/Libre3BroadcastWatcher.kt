// SPDX-License-Identifier: AGPL-3.0-or-later
// Sends each new usable live reading to the chosen apps (D71). Runs after the store has saved it.
package io.github.muelli.freistil.broadcast

import io.github.muelli.freistil.protocol.Libre3DataWatcher
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.store.readings.Libre3ReadingsMirrorSource
import java.util.concurrent.Executor

/** The user's choice. Off and no apps by default. */
interface Libre3BroadcastConfig {
    val enabled: Boolean
    val packages: Set<String>
    /** Sample time of the last reading sent. A reading at or before it is not sent again. */
    var lastSentMs: Long
}

/** Delivers one payload to one app. Throws when the app cannot receive it. */
fun interface Libre3BroadcastSender {
    fun send(packageName: String, payload: Libre3XdripPayload)
}

class Libre3BroadcastWatcher(
    private val source: Libre3ReadingsMirrorSource,
    private val config: Libre3BroadcastConfig,
    private val sender: Libre3BroadcastSender,
    private val executor: Executor,
) : Libre3DataWatcher {

    // The driver calls this on its BLE thread. It only posts a job.
    override fun onRealtime(identity: Libre3SensorIdentity, reading: Libre3GlucoseReading) {
        executor.execute { send(identity, reading.lifeCount) }
    }

    private fun send(identity: Libre3SensorIdentity, lifeCount: Int) {
        try {
            if (!config.enabled || config.packages.isEmpty()) return
            val row = source.find(identity.serialNumber, lifeCount) ?: return
            val payload = Libre3XdripPayload.from(row, identity.activatedAtMs) ?: return
            // An older reading would move the receiver back in time. Only new ones go out.
            if (payload.timeMs <= config.lastSentMs) return
            for (packageName in config.packages) {
                try {
                    sender.send(packageName, payload)
                } catch (e: Exception) {
                    // One app that fails does not stop the others.
                    Libre3Log.w("broadcast: send failed (${e.javaClass.simpleName})")
                }
            }
            config.lastSentMs = payload.timeMs
        } catch (e: Exception) {
            Libre3Log.w("broadcast: failed (${e.javaClass.simpleName})")
        }
    }
}
