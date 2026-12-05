// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.scan

import androidx.annotation.StringRes
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure

object Libre3ScanMessages {

    // Code B1 is the account ID refusal. The sensor rejects this phone's receiver ID.
    // Juggluco@81f5968:Common/src/libre3/java/tk/glucodata/libre3/NFC.java:63
    const val SENSOR_CODE_ACCOUNT_REFUSED = 0xB1

    /** The text resource for a state. */
    @StringRes
    fun textFor(state: Libre3ScanState): Int = when (state) {
        Libre3ScanState.Waiting -> R.string.scan_hold
        Libre3ScanState.KeyMaterialMissing -> R.string.scan_key_material_missing
        Libre3ScanState.NfcUnavailable -> R.string.scan_nfc_off
        Libre3ScanState.Done -> R.string.scan_done
        is Libre3ScanState.Failed -> failureText(state)
    }

    @StringRes
    private fun failureText(state: Libre3ScanState.Failed): Int = when {
        // The gate decides that the sensor has ended. The screen does not read the codes.
        state.sensorEnded -> R.string.scan_error_ended
        else -> when (state.failure) {
            Libre3NfcFailure.NOT_A_LIBRE3_SENSOR -> R.string.scan_error_not_sensor
            Libre3NfcFailure.SENSOR_REFUSED -> when (state.sensorCode) {
                SENSOR_CODE_ACCOUNT_REFUSED -> R.string.scan_error_account
                null -> R.string.scan_error_refused
                else -> R.string.scan_error_refused_code
            }
            Libre3NfcFailure.LINK_LOST -> R.string.scan_error_link_lost
            Libre3NfcFailure.PHONE_STORAGE_FAILED -> R.string.scan_error_storage
            Libre3NfcFailure.SAME_SENSOR_OTHER_SLOT -> R.string.scan_key_material_missing
        }
    }

    /** Two upper-case hex digits. */
    fun codeText(code: Int): String = "%02X".format(code)
}
