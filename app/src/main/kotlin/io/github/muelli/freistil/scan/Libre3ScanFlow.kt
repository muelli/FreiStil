// SPDX-License-Identifier: AGPL-3.0-or-later
// D38: no A0 or A8 command without key material. The check runs before the reader
// turns on, and again as the veto of the NFC session.
package io.github.muelli.freistil.scan

import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure

class Libre3ScanFlow(private val keyMaterialReady: () -> Boolean) {

    /** The current state. Starts as [Libre3ScanState.Waiting]. */
    var state: Libre3ScanState = Libre3ScanState.Waiting
        private set

    /** Key material is checked first, then NFC. */
    fun start(nfcOn: Boolean): Libre3ScanState {
        state = when {
            !keyMaterialReady() -> Libre3ScanState.KeyMaterialMissing
            !nfcOn -> Libre3ScanState.NfcUnavailable
            else -> Libre3ScanState.Waiting
        }
        return state
    }

    /** The NFC session asks this before a command. True stops the scan. */
    fun veto(serialNumber: String): Boolean = !keyMaterialReady()

    fun onStored(): Libre3ScanState {
        state = Libre3ScanState.Done
        return state
    }

    /** A veto failure means the key material is missing. */
    fun onFailed(failure: Libre3NfcFailure, sensorCode: Int?, sensorEnded: Boolean = false): Libre3ScanState {
        state = if (failure == Libre3NfcFailure.SAME_SENSOR_OTHER_SLOT) {
            Libre3ScanState.KeyMaterialMissing
        } else {
            Libre3ScanState.Failed(failure, sensorCode, sensorEnded)
        }
        return state
    }
}
