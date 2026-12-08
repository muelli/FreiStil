// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP40, rule 3). Read-only for the implementing worker.
// The sensor end comes from the stored activation time and wear time (D79 uses the same fields).
package io.github.muelli.freistil.ui

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import java.util.Locale
import org.junit.Test

class Libre3SensorLifeTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
        const val WEAR_MINUTES = 21_600 // 15 days, as in the real patch info of WP38.
    }

    @Test
    fun theEndIsActivationPlusWearTime() {
        assertThat(Libre3SensorLife.endsAtMs(NOW, WEAR_MINUTES)).isEqualTo(NOW + WEAR_MINUTES * MINUTE)
    }

    @Test
    fun anUnknownActivationOrWearTimeGivesNoEnd() {
        // Zero marks an unknown value in the sensor store.
        assertThat(Libre3SensorLife.endsAtMs(0L, WEAR_MINUTES)).isNull()
        assertThat(Libre3SensorLife.endsAtMs(NOW, 0)).isNull()
    }

    @Test
    fun theRemainingMinutesAreRoundedUp() {
        val end = NOW + 90 * MINUTE
        assertThat(Libre3SensorLife.remainingMinutes(end, NOW)).isEqualTo(90)
        assertThat(Libre3SensorLife.remainingMinutes(end, NOW + 1)).isEqualTo(90)
        assertThat(Libre3SensorLife.remainingMinutes(end, NOW + MINUTE)).isEqualTo(89)
        assertThat(Libre3SensorLife.remainingMinutes(end, end - 1)).isEqualTo(1)
    }

    @Test
    fun anEndedSensorHasZeroMinutesLeft() {
        val end = NOW
        assertThat(Libre3SensorLife.remainingMinutes(end, end)).isEqualTo(0)
        assertThat(Libre3SensorLife.remainingMinutes(end, end + 60 * MINUTE)).isEqualTo(0)
    }

    private fun map(endsAtMs: Long?, hasSensor: Boolean = true): Libre3HomeUi {
        val newest = Libre3DisplayReading(NOW - MINUTE, 123, "Flat")
        return Libre3HomeStateMapper.map(
            hasSensor, Libre3WarmupState(Phase.READY), newest, listOf(newest), NOW,
            Libre3GlucoseUnit.MGDL, Locale.US, sensorEndsAtMs = endsAtMs,
        )
    }

    @Test
    fun theMapperGivesTheRemainingMinutes() {
        assertThat(map(NOW + 3 * 24 * 60 * MINUTE).sensorRemainingMinutes).isEqualTo(3 * 24 * 60)
        assertThat(map(NOW - MINUTE).sensorRemainingMinutes).isEqualTo(0)
    }

    @Test
    fun theMapperGivesNothingWithoutAnEndOrASensor() {
        assertThat(map(null).sensorRemainingMinutes).isNull()
        assertThat(map(NOW + 60 * MINUTE, hasSensor = false).sensorRemainingMinutes).isNull()
    }
}
