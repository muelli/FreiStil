// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP8b, rule 3). Read-only for the implementing worker.
// Activation error answer: four bytes 00 A5 01 <code>
// (Juggluco@81f5968:Common/src/main/cpp/libre3/nfc.cpp:150-154 and 250-256;
// LibreCRDroid@30b9091:protocol/src/main/kotlin/re/abbot/librecr/protocol/pairing/Libre3NfcModels.kt:78-91,
// its test frame "00a501b1" in protocol/src/test/kotlin/re/abbot/librecr/protocol/NfcActivationModelsTest.kt:22-26).
// An answer that starts with A5 gets the leading 00 (Libre3NfcModels.kt:173-181).
// The references do not give the meaning of a code (D47), so only the code is returned.
package io.github.muelli.freistil.protocol.nfc

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class Libre3NfcRefusalTest {

    private fun raw(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test
    fun theReferenceFrameGivesCodeB1() {
        assertThat(Libre3NfcRefusal.errorCode(raw("00a501b1"))).isEqualTo(0xB1)
    }

    @Test
    fun anyCodeIsReturned() {
        assertThat(Libre3NfcRefusal.errorCode(raw("00a5010f"))).isEqualTo(0x0F)
        assertThat(Libre3NfcRefusal.errorCode(raw("00a501ff"))).isEqualTo(0xFF)
    }

    @Test
    fun anAnswerWithoutTheLeadingZeroIsReadToo() {
        assertThat(Libre3NfcRefusal.errorCode(raw("a501b1"))).isEqualTo(0xB1)
    }

    @Test
    fun anActivationAnswerIsNotAnError() {
        assertThat(Libre3NfcRefusal.errorCode(raw("00a50058f9b8df22cc02bafbbbfc2bee698e6e"))).isNull()
    }

    @Test
    fun aFrameOfAnotherLengthIsNotAnError() {
        assertThat(Libre3NfcRefusal.errorCode(raw("00a501b1ff"))).isNull()
        assertThat(Libre3NfcRefusal.errorCode(raw("00a501"))).isNull()
        assertThat(Libre3NfcRefusal.errorCode(ByteArray(0))).isNull()
    }

    @Test
    fun aFrameWithAnotherMarkerIsNotAnError() {
        assertThat(Libre3NfcRefusal.errorCode(raw("00a502b1"))).isNull()
        assertThat(Libre3NfcRefusal.errorCode(raw("01a501b1"))).isNull()
        assertThat(Libre3NfcRefusal.errorCode(raw("00a401b1"))).isNull()
    }
}
