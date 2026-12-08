// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP43, rule 3). Read-only for the implementing worker.
// D106: the home graph shows the target range as a band. The mapper passes it on with a sensor only.
package io.github.muelli.freistil.ui

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import java.util.Locale
import org.junit.Test

class Libre3HomeTargetTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
    }

    private fun map(target: IntRange?, hasSensor: Boolean = true): Libre3HomeUi {
        val newest = Libre3DisplayReading(NOW - 60_000L, 123, "Flat")
        return Libre3HomeStateMapper.map(
            hasSensor, Libre3WarmupState(Phase.READY), newest, listOf(newest), NOW,
            Libre3GlucoseUnit.MGDL, Locale.US, target = target,
        )
    }

    @Test
    fun theTargetIsPassedOn() {
        assertThat(map(70..180).target).isEqualTo(70..180)
    }

    @Test
    fun noSensorNoTarget() {
        assertThat(map(70..180, hasSensor = false).target).isNull()
        assertThat(map(null).target).isNull()
    }

    @Test
    fun theScreenshotSampleShowsTheBand() {
        assertThat(io.github.muelli.freistil.HomeSamples.fresh.target).isEqualTo(70..180)
    }
}
