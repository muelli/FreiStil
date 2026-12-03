// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP25c). The worker fills in the bodies and keeps the signatures.
package io.github.muelli.freistil.demo

import android.content.Context
import android.content.SharedPreferences
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.service.Libre3LiveState
import io.github.muelli.freistil.store.Libre3StoreFactory
import java.time.ZoneId

/**
 * Keeps the demo store current. The home screen calls [tick] before each read.
 *
 * @param publish gives the phase to the screen. The app gives Libre3LiveState.warmup.
 */
class Libre3DemoRunner(
    private val prefs: SharedPreferences,
    private val feeder: Libre3DemoFeeder,
    private val publish: (Libre3WarmupState) -> Unit,
) {

    /** The anchor. The first call stores [nowMs]; later calls give the stored value. */
    fun anchor(nowMs: Long): Long {
        val stored = prefs.getLong(KEY_ANCHOR, 0L)
        if (stored != 0L) return stored
        // Commit at once. The anchor must hold before the first readings are written.
        prefs.edit().putLong(KEY_ANCHOR, nowMs).commit()
        return nowMs
    }

    /** Fills the store up to [nowMs], then publishes the phase. Returns the rows written. Synchronized. */
    @Synchronized
    fun tick(nowMs: Long): Int {
        val anchorMs = anchor(nowMs)
        val written = feeder.fillUpTo(anchorMs, nowMs)
        publish(Libre3DemoData.warmupState(anchorMs, nowMs))
        return written
    }

    companion object {
        const val PREFS_NAME = "freistil_demo"
        const val KEY_ANCHOR = "anchor_ms"

        /** The runner of the app: the store's readingsWriter, the system time zone, Libre3LiveState. */
        fun forApp(context: Context): Libre3DemoRunner {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val writer = Libre3StoreFactory.readingsWriter(app)
            val feeder = Libre3DemoFeeder(
                sink = { serial, activatedAtMs, wearMinutes, warmupMinutes, reading ->
                    writer.repository.addRealtime(serial, activatedAtMs, wearMinutes, warmupMinutes, reading)
                },
                newestLifeCount = writer::newestLifeCount,
                zone = ZoneId.systemDefault(),
                transaction = { writer.inTransaction(it) },
            )
            return Libre3DemoRunner(prefs, feeder) { Libre3LiveState.warmup.value = it }
        }
    }
}
