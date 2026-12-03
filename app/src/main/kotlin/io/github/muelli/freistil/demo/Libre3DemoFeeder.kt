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
    fun fillUpTo(anchorMs: Long, nowMs: Long): Int {
        var accepted = 0
        transaction {
            val fromMs = anchorMs - Libre3DemoData.HISTORY_MS
            val lastIndex = Libre3DemoData.sensorIndex(anchorMs, nowMs)
            for (index in Libre3DemoData.sensorIndex(anchorMs, fromMs)..lastIndex) {
                val sensor = Libre3DemoData.sensor(anchorMs, index)
                // Read the store inside the transaction, so no other writer slips in.
                val afterStored = (newestLifeCount(sensor.serial) ?: -1) + 1
                // Ceiling of the first minute, so the window starts at or after fromMs.
                val firstLife = Math.floorDiv(fromMs - sensor.activatedAtMs + 59_999L, 60_000L)
                val startLife = maxOf(firstLife, afterStored.toLong(), Libre3DemoData.WARMUP_MINUTES.toLong())
                val lastLife = Math.floorDiv(nowMs - sensor.activatedAtMs, 60_000L)
                val endLife = minOf(lastLife, Libre3DemoData.WEAR_MINUTES - 1L)
                for (life in startLife..endLife) {
                    val timeMs = sensor.activatedAtMs + life * 60_000L
                    val reading = Libre3DemoData.reading(sensor, timeMs, zone) ?: continue
                    val ok = sink.write(
                        sensor.serial,
                        sensor.activatedAtMs,
                        Libre3DemoData.WEAR_MINUTES,
                        Libre3DemoData.WARMUP_MINUTES,
                        reading,
                    )
                    if (ok) accepted++
                }
            }
        }
        return accepted
    }
}
