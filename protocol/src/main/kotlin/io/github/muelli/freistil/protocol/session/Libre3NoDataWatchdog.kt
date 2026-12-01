// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.session

/**
 * Expires when no data-plane message arrives for [limitMs].
 *
 * Nothing happens until [start] is called. [stop] makes it quiet again.
 */
class Libre3NoDataWatchdog(val limitMs: Long = LIMIT_MS) {

    private var lastMarkMs: Long? = null

    /** Starts the wait at [nowMs]. */
    fun start(nowMs: Long) {
        lastMarkMs = nowMs
    }

    /** Restarts the wait. Does nothing when the watchdog is not started. */
    fun onMessage(nowMs: Long) {
        if (lastMarkMs != null) {
            lastMarkMs = nowMs
        }
    }

    /** Stops the watchdog. It never expires again until started. */
    fun stop() {
        lastMarkMs = null
    }

    /** True when the limit has passed since the last mark. Never true when not started. */
    fun isExpired(nowMs: Long): Boolean {
        val lastMark = lastMarkMs ?: return false
        return nowMs - lastMark >= limitMs
    }

    /** Milliseconds left until expiry. Null when not started. Never below 0. */
    fun msUntilExpiry(nowMs: Long): Long? {
        val lastMark = lastMarkMs ?: return null
        return maxOf(0L, lastMark + limitMs - nowMs)
    }

    companion object {
        // D43
        const val LIMIT_MS = 5 * 60_000L
    }
}
