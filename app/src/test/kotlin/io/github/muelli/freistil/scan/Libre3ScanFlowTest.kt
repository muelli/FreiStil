// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12e, rule 3). Read-only for the implementing worker.
// D38: no A0/A8 without key material, checked before the reader turns on and again by the session veto.
// D47: an error answer shows its code only. The screen warns about the wear time before the scan.
package io.github.muelli.freistil.scan

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import org.junit.Test

class Libre3ScanFlowTest {

    private var keyMaterial = true
    private val flow = Libre3ScanFlow(keyMaterialReady = { keyMaterial })

    @Test
    fun withKeyMaterialAndNfcTheScanWaitsForTheSensor() {
        assertThat(flow.start(nfcOn = true)).isEqualTo(Libre3ScanState.Waiting)
        assertThat(flow.state).isEqualTo(Libre3ScanState.Waiting)
    }

    @Test
    fun withoutKeyMaterialTheReaderMustStayOff() {
        keyMaterial = false
        val state = flow.start(nfcOn = true)
        assertThat(state).isEqualTo(Libre3ScanState.KeyMaterialMissing)
        assertThat(state.readerOn).isFalse()
    }

    @Test
    fun keyMaterialIsCheckedBeforeNfc() {
        keyMaterial = false
        assertThat(flow.start(nfcOn = false)).isEqualTo(Libre3ScanState.KeyMaterialMissing)
    }

    @Test
    fun withoutNfcTheReaderStaysOff() {
        val state = flow.start(nfcOn = false)
        assertThat(state).isEqualTo(Libre3ScanState.NfcUnavailable)
        assertThat(state.readerOn).isFalse()
    }

    @Test
    fun onlyWaitingAndFailedKeepTheReaderOn() {
        assertThat(Libre3ScanState.Waiting.readerOn).isTrue()
        assertThat(Libre3ScanState.Failed(Libre3NfcFailure.LINK_LOST, null).readerOn).isTrue()
        assertThat(Libre3ScanState.Done.readerOn).isFalse()
    }

    @Test
    fun theVetoStopsTheScanWhenKeyMaterialIsGone() {
        assertThat(flow.veto("3RRC989AQQ")).isFalse()
        keyMaterial = false
        assertThat(flow.veto("3RRC989AQQ")).isTrue()
    }

    @Test
    fun aStoredSensorEndsTheScan() {
        flow.start(nfcOn = true)
        assertThat(flow.onStored()).isEqualTo(Libre3ScanState.Done)
        assertThat(flow.state).isEqualTo(Libre3ScanState.Done)
    }

    @Test
    fun aFailureIsKeptWithItsCode() {
        flow.start(nfcOn = true)
        assertThat(flow.onFailed(Libre3NfcFailure.SENSOR_REFUSED, 0xB1))
            .isEqualTo(Libre3ScanState.Failed(Libre3NfcFailure.SENSOR_REFUSED, 0xB1))
    }

    @Test
    fun aVetoFailureMeansKeyMaterialIsMissing() {
        flow.start(nfcOn = true)
        keyMaterial = false
        assertThat(flow.onFailed(Libre3NfcFailure.SAME_SENSOR_OTHER_SLOT, null)).isEqualTo(Libre3ScanState.KeyMaterialMissing)
    }

    @Test
    fun everyStateHasItsText() {
        assertThat(Libre3ScanMessages.textFor(Libre3ScanState.Waiting)).isEqualTo(R.string.scan_hold)
        assertThat(Libre3ScanMessages.textFor(Libre3ScanState.KeyMaterialMissing)).isEqualTo(R.string.scan_key_material_missing)
        assertThat(Libre3ScanMessages.textFor(Libre3ScanState.NfcUnavailable)).isEqualTo(R.string.scan_nfc_off)
        assertThat(Libre3ScanMessages.textFor(Libre3ScanState.Done)).isEqualTo(R.string.scan_done)
    }

    @Test
    fun everyFailureHasItsText() {
        fun text(failure: Libre3NfcFailure, code: Int? = null) = Libre3ScanMessages.textFor(Libre3ScanState.Failed(failure, code))
        assertThat(text(Libre3NfcFailure.NOT_A_LIBRE3_SENSOR)).isEqualTo(R.string.scan_error_not_sensor)
        assertThat(text(Libre3NfcFailure.SENSOR_REFUSED)).isEqualTo(R.string.scan_error_refused)
        assertThat(text(Libre3NfcFailure.SENSOR_REFUSED, 0xB2)).isEqualTo(R.string.scan_error_refused_code)
        assertThat(text(Libre3NfcFailure.LINK_LOST)).isEqualTo(R.string.scan_error_link_lost)
        assertThat(text(Libre3NfcFailure.PHONE_STORAGE_FAILED)).isEqualTo(R.string.scan_error_storage)
        assertThat(text(Libre3NfcFailure.SAME_SENSOR_OTHER_SLOT)).isEqualTo(R.string.scan_key_material_missing)
    }

    @Test
    fun theCodeIsTwoUpperCaseHexDigits() {
        assertThat(Libre3ScanMessages.codeText(0xB1)).isEqualTo("B1")
        assertThat(Libre3ScanMessages.codeText(0x0F)).isEqualTo("0F")
    }
}
