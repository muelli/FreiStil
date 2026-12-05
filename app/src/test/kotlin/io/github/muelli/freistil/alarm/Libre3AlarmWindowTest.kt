// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29c1, rule 3). Read-only for the implementing worker.
// A sensor counts as running from the end of its warm-up to the end of its wear time (D79).
package io.github.muelli.freistil.alarm

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3AlarmWindowTest {

    private val minute = 60_000L
    private val start = 1_800_000_000_000L

    private fun since(now: Long, activatedAt: Long = start, newest: Long? = null) =
        Libre3AlarmWindow.activeSinceMs(
            activatedAtMs = activatedAt,
            warmupMinutes = 60,
            wearMinutes = 21600,
            newestTimeMs = newest,
            nowMs = now,
        )

    @Test
    fun duringTheWarmupNoSensorRuns() {
        assertThat(since(start + 59 * minute)).isNull()
    }

    @Test
    fun afterTheWarmupTheSensorRunsFromItsEnd() {
        assertThat(since(start + 60 * minute)).isEqualTo(start + 60 * minute)
        assertThat(since(start + 5 * 24 * 60 * minute)).isEqualTo(start + 60 * minute)
    }

    @Test
    fun afterTheWearTimeNoSensorRuns() {
        assertThat(since(start + 21600 * minute - 1)).isEqualTo(start + 60 * minute)
        assertThat(since(start + 21600 * minute)).isNull()
    }

    @Test
    fun anUnknownActivationTimeUsesTheNewestReading() {
        assertThat(since(start, activatedAt = 0L, newest = start - minute)).isEqualTo(start - minute)
        assertThat(since(start, activatedAt = 0L, newest = null)).isNull()
    }

    @Test
    fun anUnknownWearTimeHasNoEnd() {
        val s = Libre3AlarmWindow.activeSinceMs(start, 60, 0, null, start + 400 * 24 * 60 * minute)
        assertThat(s).isEqualTo(start + 60 * minute)
    }
}
