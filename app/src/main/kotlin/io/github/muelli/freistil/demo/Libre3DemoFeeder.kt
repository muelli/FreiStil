// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP25a). The worker fills in the bodies and keeps the signatures.
package io.github.muelli.freistil.demo

import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import java.time.ZoneId

/** Where the feeder writes. The app gives the store's addRealtime. */
fun interface Libre3DemoSink {
    fun write(
        serial: String,
        activatedAtMs: Long,
        wearMinutes: Int,
        warmupMinutes: Int,
        reading: Libre3GlucoseReading,
    ): Boolean
}

/**
 * Writes the made-up readings that the store does not have yet.
 *
 * @param newestLifeCount the newest stored life count of a serial, or null.
 * @param transaction runs a block in one store transaction.
 */
class Libre3DemoFeeder(
    private val sink: Libre3DemoSink,
    private val newestLifeCount: (serial: String) -> Int?,
    private val zone: ZoneId,
    private val transaction: (block: () -> Unit) -> Unit = { it() },
) {

    /**
     * Writes every minute from anchorMs - HISTORY_MS to [nowMs] that is not stored yet.
     *
     * Per sensor it starts after the newest stored life count. All writes run in one transaction.
     * Returns the number of writes the sink accepted.
     */
    fun fillUpTo(anchorMs: Long, nowMs: Long): Int = TODO()
}
