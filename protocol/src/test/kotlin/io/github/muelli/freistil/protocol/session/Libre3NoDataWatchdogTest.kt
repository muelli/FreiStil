// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10b, rule 3). Read-only for the implementing worker.
// Limit of 5 minutes without any data-plane message: decided by the human (D43).
package io.github.muelli.freistil.protocol.session

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class Libre3NoDataWatchdogTest {

    @Test
    fun theLimitIsFiveMinutes() {
        assertThat(Libre3NoDataWatchdog.LIMIT_MS).isEqualTo(5 * 60_000L)
        assertThat(Libre3NoDataWatchdog().limitMs).isEqualTo(Libre3NoDataWatchdog.LIMIT_MS)
    }

    @Test
    fun aWatchdogThatWasNotStartedNeverExpires() {
        val watchdog = Libre3NoDataWatchdog()
        assertThat(watchdog.isExpired(Long.MAX_VALUE / 2)).isFalse()
        assertThat(watchdog.msUntilExpiry(0)).isNull()
    }

    @Test
    fun itExpiresAtTheLimitAfterTheStart() {
        val watchdog = Libre3NoDataWatchdog(limitMs = 1_000)
        watchdog.start(10_000)
        assertThat(watchdog.isExpired(10_999)).isFalse()
        assertThat(watchdog.isExpired(11_000)).isTrue()
    }

    @Test
    fun eachMessageStartsTheWaitAgain() {
        val watchdog = Libre3NoDataWatchdog(limitMs = 1_000)
        watchdog.start(0)
        watchdog.onMessage(900)
        assertThat(watchdog.isExpired(1_500)).isFalse()
        assertThat(watchdog.isExpired(1_900)).isTrue()
    }

    @Test
    fun theTimeLeftCountsDownAndStopsAtZero() {
        val watchdog = Libre3NoDataWatchdog(limitMs = 1_000)
        watchdog.start(0)
        assertThat(watchdog.msUntilExpiry(250)).isEqualTo(750)
        assertThat(watchdog.msUntilExpiry(5_000)).isEqualTo(0)
    }

    @Test
    fun stopMakesItQuietAgain() {
        val watchdog = Libre3NoDataWatchdog(limitMs = 1_000)
        watchdog.start(0)
        watchdog.stop()
        assertThat(watchdog.isExpired(10_000)).isFalse()
    }

    @Test
    fun aMessageBeforeTheStartDoesNothing() {
        val watchdog = Libre3NoDataWatchdog(limitMs = 1_000)
        watchdog.onMessage(0)
        assertThat(watchdog.isExpired(10_000)).isFalse()
    }
}
