// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.nfc

/** Error codes in an NFC answer that the session must tell apart. */
object Libre3NfcRefusal {
    // The sensor refuses A0/A8 with a receiver ID it was not activated with (LibreCRKit@a86b92f:protocol.md lines 34-38).
    const val WRONG_RECEIVER_ID: Byte = 0xB1.toByte()

    /** True when [answer] has the error flag (bit 0 of byte 0) and the code [WRONG_RECEIVER_ID]. */
    fun isWrongReceiverId(answer: ByteArray): Boolean =
        answer.size >= 2 && (answer[0].toInt() and 0x01) != 0 && answer[1] == WRONG_RECEIVER_ID
}
