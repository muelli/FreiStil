// SPDX-License-Identifier: AGPL-3.0-or-later
// D101: an A1 answer from a real Libre 3 Plus after its end, sniffed with a Proxmark3 by the
// human on 2026-12-06 while the Libre app read it. The serial is replaced; no UID is kept.
package io.github.muelli.freistil.protocol.nfc

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class Libre3NfcRealPatchInfoTest {

    private fun bytes(hex: String): ByteArray =
        hex.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    // 29 bytes without CRC. Bytes 18..26 are the dummy serial "0AAAAAAAA".
    private val answer = bytes(
        "00 a5 00 01 00 02 00 01 00 60 54 1e 02 04 01 04 0c 08 " +
            "30 41 41 41 41 41 41 41 41 25 83",
    )

    @Test
    fun theLibreAppSendsTheSamePatchInfoCommand() {
        assertThat(Libre3NfcCommands.patchInfoFrame()).isEqualTo(bytes("02 a1 7a"))
    }

    @Test
    fun theRealAnswerReadsAsAnEndedLibre3Plus() {
        val info = Libre3NfcCommands.parsePatchInfo(answer)
        assertThat(info.state).isEqualTo(0x08.toByte())
        assertThat(info.serialNumber).isEqualTo("0AAAAAAAA")
        assertThat(info.generation).isEqualTo(1)
        assertThat(info.isPlus).isTrue()
        assertThat(info.wearDurationMinutes).isEqualTo(21600)
        assertThat(info.warmupMinutes).isEqualTo(60)
        assertThat(info.productType).isEqualTo(4)
        assertThat(info.firmwareVersion).isEqualTo("1.4.2.30")
    }
}
