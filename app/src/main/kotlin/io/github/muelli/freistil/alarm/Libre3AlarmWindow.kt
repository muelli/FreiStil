// SPDX-License-Identifier: AGPL-3.0-or-later
// Window in which a sensor counts as running, from D79.
package io.github.muelli.freistil.alarm

object Libre3AlarmWindow {

    /**
     * Start of the running window, or null when no sensor runs at [nowMs].
     * An unknown activation time falls back to the newest reading.
     */
    fun activeSinceMs(
        activatedAtMs: Long,
        warmupMinutes: Int,
        wearMinutes: Int,
        newestTimeMs: Long?,
        nowMs: Long,
    ): Long? {
        // Zero marks an unknown activation time.
        if (activatedAtMs <= 0L) return newestTimeMs
        val start = activatedAtMs + warmupMinutes * 60_000L
        if (nowMs < start) return null
        // Zero wear time means the end is unknown.
        if (wearMinutes > 0 && nowMs >= activatedAtMs + wearMinutes * 60_000L) return null
        return start
    }
}
