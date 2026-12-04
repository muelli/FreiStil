// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP28, rule 3). Read-only for the implementing worker.
// Code B1 is the account ID refusal (Juggluco@81f5968:Common/src/libre3/java/tk/glucodata/libre3/NFC.java:63).
// The screen then points to the account ID setting. Other codes keep the plain text (D47).
package io.github.muelli.freistil.scan

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import org.junit.Test

class Libre3ScanAccountMessageTest {

    @Test
    fun codeB1PointsToTheAccountSetting() {
        val state = Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB1)
        assertThat(Libre3ScanMessages.textFor(state)).isEqualTo(R.string.scan_error_account)
    }

    @Test
    fun otherCodesKeepTheCodeText() {
        val state = Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB2)
        assertThat(Libre3ScanMessages.textFor(state)).isEqualTo(R.string.scan_error_refused_code)
    }
}
