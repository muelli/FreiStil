// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP23, rule 3). Read-only for the implementing worker.
// D71, D86: the xDrip broadcast payload. Trend names: xDrip@bc85cfc Dex_Constants.java:87-96, 144-156.
package io.github.muelli.freistil.broadcast

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.github.muelli.freistil.store.readings.Libre3StoredReading
import org.junit.Test

class Libre3XdripPayloadTest {

    private fun row(mgdl: Int? = 123, rate: Double? = 1.2, usable: Boolean = true) = Libre3StoredReading(
        serial = "TEST",
        lifeCount = 100,
        timestampMs = 1_800_000_000_000L,
        glucoseMgdl = mgdl,
        rawValue = 0,
        source = "realtime",
        trend = null,
        rateOfChangeMgdlPerMin = rate,
        usable = usable,
    )

    @Test
    fun aUsableRowGivesAllSixValues() {
        val payload = Libre3XdripPayload.from(row(), sensorStartedAtMs = 1_799_000_000_000L)!!
        assertThat(payload.bgEstimateMgdl).isEqualTo(123.0)
        assertThat(payload.timeMs).isEqualTo(1_800_000_000_000L)
        assertThat(payload.slopeMgdlPerMs).isWithin(1e-12).of(1.2 / 60000.0)
        assertThat(payload.slopeName).isEqualTo("FortyFiveUp")
        assertThat(payload.sensorStartedAtMs).isEqualTo(1_799_000_000_000L)
        assertThat(payload.sourceInfo).isEqualTo("Libre3")
    }

    @Test
    fun aRowThatIsNotUsableGivesNothing() {
        assertThat(Libre3XdripPayload.from(row(usable = false), 0L)).isNull()
    }

    @Test
    fun aRowWithoutAValueGivesNothing() {
        assertThat(Libre3XdripPayload.from(row(mgdl = null), 0L)).isNull()
    }

    @Test
    fun noRateGivesNaNAndNone() {
        val payload = Libre3XdripPayload.from(row(rate = null), 0L)!!
        assertThat(payload.slopeMgdlPerMs.isNaN()).isTrue()
        assertThat(payload.slopeName).isEqualTo("NONE")
    }

    @Test
    fun theTrendNamesFollowTheXdripTable() {
        val cases = mapOf(
            41.0 to "NONE",
            3.6 to "DoubleUp",
            3.5 to "SingleUp",
            2.01 to "SingleUp",
            2.0 to "FortyFiveUp",
            1.01 to "FortyFiveUp",
            1.0 to "Flat",
            0.0 to "Flat",
            -0.99 to "Flat",
            -1.0 to "FortyFiveDown",
            -1.99 to "FortyFiveDown",
            -2.0 to "SingleDown",
            -3.49 to "SingleDown",
            -3.5 to "DoubleDown",
            -10.0 to "DoubleDown",
        )
        for ((rate, name) in cases) {
            assertWithMessage("rate $rate").that(Libre3XdripTrend.slopeName(rate)).isEqualTo(name)
        }
    }

    @Test
    fun noRateOrNaNIsNone() {
        assertThat(Libre3XdripTrend.slopeName(null)).isEqualTo("NONE")
        assertThat(Libre3XdripTrend.slopeName(Double.NaN)).isEqualTo("NONE")
    }
}
