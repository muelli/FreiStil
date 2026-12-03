// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP25c). The worker fills in the bodies and keeps the signatures.
package io.github.muelli.freistil.demo

import android.content.Context
import android.content.SharedPreferences
import io.github.muelli.freistil.protocol.Libre3WarmupState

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
    fun anchor(nowMs: Long): Long = TODO()

    /** Fills the store up to [nowMs], then publishes the phase. Returns the rows written. Synchronized. */
    fun tick(nowMs: Long): Int = TODO()

    companion object {
        const val PREFS_NAME = "freistil_demo"
        const val KEY_ANCHOR = "anchor_ms"

        /** The runner of the app: the store's readingsWriter, the system time zone, Libre3LiveState. */
        fun forApp(context: Context): Libre3DemoRunner = TODO()
    }
}
