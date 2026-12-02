// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.nfc

/** Activation error answer of the sensor: four bytes 00 A5 01 code. */
object Libre3NfcRefusal {

    /**
     * Returns the code of an activation error answer, or null when [answer] is not one.
     *
     * The references give no meaning for a code. The screen shows the code only (D47).
     */
    fun errorCode(answer: ByteArray): Int? {
        // An answer that starts with A5 gets a leading 00 first (LibreCRDroid@30b9091:protocol/src/main/kotlin/re/abbot/librecr/protocol/pairing/Libre3NfcModels.kt:173-181).
        val frame = if (answer.firstOrNull() == 0xA5.toByte()) byteArrayOf(0x00.toByte()) + answer else answer
        // Size 4 and bytes 00 A5 01 (Juggluco@81f5968:Common/src/main/cpp/libre3/nfc.cpp:150-154, 250-256; LibreCRDroid@30b9091:protocol/src/main/kotlin/re/abbot/librecr/protocol/pairing/Libre3NfcModels.kt:78-91).
        if (frame.size != 4) return null
        if (frame[0] != 0x00.toByte() || frame[1] != 0xA5.toByte() || frame[2] != 0x01.toByte()) return null
        // Code at index 3 (LibreCRDroid@30b9091:protocol/src/main/kotlin/re/abbot/librecr/protocol/pairing/Libre3NfcModels.kt:78-91).
        return frame[3].toInt() and 0xFF
    }
}
