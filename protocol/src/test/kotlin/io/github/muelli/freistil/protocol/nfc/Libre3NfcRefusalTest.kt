// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP8, rule 3). Read-only for the implementing worker.
// 0xB1: the sensor refuses A0/A8 with a receiver ID it was not activated with
// (LibreCRKit@a86b92f:protocol.md lines 34-38). Answer flag bit 0 marks an error, the next byte is
// the code (AndroidAPS-pr5446@1d4cb5d nfc/Libre3NfcCommands.kt, checkAnswerFlag).
package io.github.muelli.freistil.protocol.nfc

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class Libre3NfcRefusalTest {

    private fun raw(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test
    fun anErrorWithCodeB1IsAWrongReceiverId() {
        assertThat(Libre3NfcRefusal.isWrongReceiverId(raw("01b1"))).isTrue()
        assertThat(Libre3NfcRefusal.isWrongReceiverId(raw("03b1ff"))).isTrue()
    }

    @Test
    fun otherCodesAreNot() {
        assertThat(Libre3NfcRefusal.isWrongReceiverId(raw("010f"))).isFalse()
        assertThat(Libre3NfcRefusal.isWrongReceiverId(raw("01b2"))).isFalse()
    }

    @Test
    fun anAnswerWithoutTheErrorFlagIsNot() {
        assertThat(Libre3NfcRefusal.isWrongReceiverId(raw("00b1"))).isFalse()
    }

    @Test
    fun shortAnswersAreNot() {
        assertThat(Libre3NfcRefusal.isWrongReceiverId(raw("01"))).isFalse()
        assertThat(Libre3NfcRefusal.isWrongReceiverId(ByteArray(0))).isFalse()
    }

    @Test
    fun theCodeIsB1() {
        assertThat(Libre3NfcRefusal.WRONG_RECEIVER_ID).isEqualTo(0xB1.toByte())
    }
}
