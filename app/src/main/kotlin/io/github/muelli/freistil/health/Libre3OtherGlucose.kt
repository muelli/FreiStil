// SPDX-License-Identifier: AGPL-3.0-or-later
// Reads glucose that other apps wrote to Health Connect, for the home graph (D57).
// A short cache keeps the 15 s refresh from reading Health Connect every time.
package io.github.muelli.freistil.health

import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.ui.Libre3GraphPoint
import kotlin.math.roundToInt

class Libre3OtherGlucose(
    private val reader: Libre3HealthReader,
    private val settings: Libre3HealthSettings,
    private val ownPackage: String,
) {

    // The last read. Null after a failure, or while the setting is off.
    private var cache: Cached? = null

    private class Cached(
        val fromMs: Long,
        val toMs: Long,
        val madeAtMs: Long,
        val records: List<Libre3OtherReading>,
    )

    /** Other apps' points from [fromMs] to [toMs], oldest first. Empty on any failure. */
    @Synchronized
    fun between(fromMs: Long, toMs: Long, nowMs: Long): List<Libre3GraphPoint> {
        if (!settings.showOthers || !reader.canRead()) {
            cache = null
            return emptyList()
        }
        val records = cache?.takeIf { reusable(it, fromMs, toMs, nowMs) }?.records
            ?: load(fromMs, toMs, nowMs)
            ?: return emptyList()
        return records
            .filter { it.packageName != ownPackage && it.timeMs in fromMs..toMs }
            .sortedBy { it.timeMs }
            .map { Libre3GraphPoint(it.timeMs, it.glucoseMgdl.roundToInt()) }
    }

    // A read still serves the window when it is young and covers the window.
    // The end may pass the read end by one age limit, because the graph moves on.
    private fun reusable(c: Cached, fromMs: Long, toMs: Long, nowMs: Long): Boolean =
        nowMs - c.madeAtMs < MAX_AGE_MS && fromMs >= c.fromMs && toMs <= c.toMs + MAX_AGE_MS

    private fun load(fromMs: Long, toMs: Long, nowMs: Long): List<Libre3OtherReading>? =
        try {
            val records = reader.read(fromMs, toMs)
            cache = Cached(fromMs, toMs, nowMs, records)
            records
        } catch (e: Exception) {
            // Keep only the class name. The message can hold app data.
            cache = null
            Libre3Log.w("other glucose: read failed (${e.javaClass.simpleName})")
            null
        }

    companion object {
        // The home screen refreshes every 15 s. A read may serve up to 60 s.
        const val MAX_AGE_MS = 60_000L
    }
}
