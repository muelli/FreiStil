// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19c, rule 3). Read-only for the implementing worker.
// D69: the SDK status of connect-client 1.1.0 maps to what the settings show.
package io.github.muelli.freistil.health

import androidx.health.connect.client.HealthConnectClient
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3HealthAvailabilityTest {

    @Test
    fun eachSdkStatusHasItsAvailability() {
        assertThat(Libre3HealthConnectClient.availabilityOf(HealthConnectClient.SDK_AVAILABLE))
            .isEqualTo(Libre3HealthAvailability.AVAILABLE)
        assertThat(Libre3HealthConnectClient.availabilityOf(HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED))
            .isEqualTo(Libre3HealthAvailability.INSTALL_OR_UPDATE)
        assertThat(Libre3HealthConnectClient.availabilityOf(HealthConnectClient.SDK_UNAVAILABLE))
            .isEqualTo(Libre3HealthAvailability.NOT_AVAILABLE)
    }

    @Test
    fun anUnknownStatusIsNotAvailable() {
        assertThat(Libre3HealthConnectClient.availabilityOf(99)).isEqualTo(Libre3HealthAvailability.NOT_AVAILABLE)
    }
}
