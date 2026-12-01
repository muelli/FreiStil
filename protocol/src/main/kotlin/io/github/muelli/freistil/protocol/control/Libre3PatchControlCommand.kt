// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from LibreCRKit@a86b92f:Sources/LibreCRKit/DataPlane/PatchControlCommand.swift (MIT, see NOTICE).
package io.github.muelli.freistil.protocol.control

import io.github.muelli.freistil.protocol.crypto.Libre3DataPlaneCrypto
import io.github.muelli.freistil.protocol.crypto.Libre3PacketKind

/**
 * One fixed command for the patch control channel.
 *
 * The constructor is private. Callers use only the factories below. No factory builds the
 * shutdown command, so the app cannot stop the sensor.
 */
class Libre3PatchControlCommand private constructor(val label: String, plaintext: ByteArray) {

    private val bytes: ByteArray = plaintext.copyOf()

    init {
        require(plaintext.size == PLAINTEXT_SIZE)
        // Byte 0x05 is the shutdown command. Refuse it in any case.
        require(plaintext[0] != 0x05.toByte())
    }

    /** A copy of the seven plaintext bytes. Changes to the copy do not change the command. */
    val plaintext: ByteArray get() = bytes.copyOf()

    /**
     * Encrypts the command and adds the packet number.
     *
     * The result is 11 ciphertext bytes, 4 tag bytes and the 2 bytes of packet number.
     * The packet number is little endian, as in `DataFrame.swift`.
     */
    fun toWriteFrame(crypto: Libre3DataPlaneCrypto, sequence: Int): ByteArray {
        // Write commands use kind 0 with descriptor 00 00 00 (DataPlaneCrypto.swift line 24).
        val sealed = crypto.encrypt(bytes, sequence, Libre3PacketKind.KIND_0)
        return sealed + byteArrayOf(
            (sequence and 0xFF).toByte(),
            ((sequence shr 8) and 0xFF).toByte(),
        )
    }

    companion object {
        /** Seven plaintext bytes, as in `PatchControlCommand.swift`. */
        const val PLAINTEXT_SIZE = 7

        // Command byte of the range commands (PatchControlCommand.swift lines 20-46).
        private const val COMMAND_RANGE = 0x01

        // Selector byte. The Swift default is 0x01 (PatchControlCommand.swift lines 20-46).
        private const val SELECTOR_GREATER_EQUAL = 0x01

        // Command byte of the event log command (PatchControlCommand.swift lines 48-54).
        private const val COMMAND_EVENT_LOG = 0x04

        // Command byte of the factory data command (PatchControlCommand.swift lines 56-62).
        private const val COMMAND_FACTORY_DATA = 0x06

        // Stream byte for the historical stream (HistoricalBackfill.swift lines 55-76).
        private const val STREAM_HISTORICAL = 0x00

        // Stream byte for the clinical stream (HistoricalBackfill.swift lines 55-76).
        private const val STREAM_CLINICAL = 0x01

        /** Asks for historical records from [lifeCount] on. */
        fun historicalBackfillFrom(lifeCount: Int): Libre3PatchControlCommand =
            backfillGreaterEqual("historic", STREAM_HISTORICAL, lifeCount)

        /** Asks for clinical records from [lifeCount] on. */
        fun clinicalBackfillFrom(lifeCount: Int): Libre3PatchControlCommand =
            backfillGreaterEqual("clinical", STREAM_CLINICAL, lifeCount)

        /** Asks for event log entries from [index] on. */
        fun eventLogFrom(index: Int): Libre3PatchControlCommand {
            require(index in 0..255)
            return Libre3PatchControlCommand(
                label = "event log >= $index",
                plaintext = byteArrayOf(COMMAND_EVENT_LOG.toByte(), index.toByte(), 0, 0, 0, 0, 0),
            )
        }

        /** Asks for the factory data block. */
        fun factoryData(): Libre3PatchControlCommand =
            Libre3PatchControlCommand(
                label = "factory data",
                plaintext = byteArrayOf(COMMAND_FACTORY_DATA.toByte(), 0, 0, 0, 0, 0, 0),
            )

        private fun backfillGreaterEqual(
            streamLabel: String,
            stream: Int,
            lifeCount: Int,
        ): Libre3PatchControlCommand {
            require(lifeCount in 0..65535)
            // Layout: command, stream, selector, life count low, life count high, 0, 0.
            // Bytes 5 and 6 are the unused aux field and stay 0 (PatchControlCommand.swift lines 81-102).
            return Libre3PatchControlCommand(
                label = "$streamLabel >= $lifeCount",
                plaintext = byteArrayOf(
                    COMMAND_RANGE.toByte(),
                    stream.toByte(),
                    SELECTOR_GREATER_EQUAL.toByte(),
                    (lifeCount and 0xFF).toByte(),
                    ((lifeCount shr 8) and 0xFF).toByte(),
                    0,
                    0,
                ),
            )
        }
    }
}
