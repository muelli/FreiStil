// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.scan

import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure

/** The state of the scan screen. */
sealed interface Libre3ScanState {

    /** True when the NFC reader may stay on. */
    val readerOn: Boolean

    /** The reader waits for a sensor. */
    data object Waiting : Libre3ScanState {
        override val readerOn = true
    }

    /** No key material. The reader stays off. */
    data object KeyMaterialMissing : Libre3ScanState {
        override val readerOn = false
    }

    /** NFC is off or missing. The reader stays off. */
    data object NfcUnavailable : Libre3ScanState {
        override val readerOn = false
    }

    /** The sensor is stored. The scan ends. */
    data object Done : Libre3ScanState {
        override val readerOn = false
    }

    /**
     * The scan failed. The gate opens again, so the user can scan again.
     * [sensorEnded] means the sensor has ended (D83). The user must use a new sensor.
     */
    data class Failed(
        val failure: Libre3NfcFailure,
        val sensorCode: Int?,
        val sensorEnded: Boolean = false,
    ) : Libre3ScanState {
        override val readerOn = true
    }
}
