// SPDX-License-Identifier: AGPL-3.0-or-later
// The sensor end is the activation time plus the wear time. Both come from the sensor store.
package io.github.muelli.freistil.ui

object Libre3SensorLife {

    private const val MINUTE_MS = 60_000L

    /** The end of the sensor, or null when the activation or the wear time is unknown. */
    fun endsAtMs(activatedAtMs: Long, wearMinutes: Int): Long? {
        // Zero marks an unknown value in the sensor store.
        if (activatedAtMs <= 0L || wearMinutes <= 0) return null
        return activatedAtMs + wearMinutes * MINUTE_MS
    }

    /** Whole minutes until the end, rounded up. Never below zero. */
    fun remainingMinutes(endsAtMs: Long, nowMs: Long): Int {
        val leftMs = endsAtMs - nowMs
        if (leftMs <= 0L) return 0
        return ((leftMs + MINUTE_MS - 1) / MINUTE_MS).toInt()
    }
}
