// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from LibreCRKit@a86b92f:Sources/LibreCRKit/DataPlane/DataPlaneDecoder.swift (MIT, see NOTICE).
package io.github.muelli.freistil.protocol.backfill

import io.github.muelli.freistil.protocol.crypto.Libre3CryptoException
import io.github.muelli.freistil.protocol.crypto.Libre3DataPlaneCrypto
import io.github.muelli.freistil.protocol.crypto.Libre3DecryptedPacket
import io.github.muelli.freistil.protocol.crypto.Libre3PacketKind
import io.github.muelli.freistil.protocol.gatt.Libre3BluetoothUuids
import io.github.muelli.freistil.protocol.parse.Libre3DataFrame

/** Maps each data channel to the packet kind it normally uses. */
object Libre3DataPlaneChannels {

    /**
     * The first kind to try on [characteristic], or null when no kind is preferred.
     * The UUID is compared in upper case.
     */
    fun preferredKind(characteristic: String): Libre3PacketKind? =
        // Preferred kinds (DataPlaneDecoder.swift lines 34-45).
        when (characteristic.uppercase()) {
            Libre3BluetoothUuids.PATCH_STATUS -> Libre3PacketKind.KIND_2
            Libre3BluetoothUuids.GLUCOSE_DATA -> Libre3PacketKind.KIND_3
            Libre3BluetoothUuids.HISTORIC_DATA -> Libre3PacketKind.KIND_4
            else -> null
        }

    /**
     * Decrypts one frame. It tries the preferred kind first.
     * When that fails, it tries every kind (DataPlaneDecoder.swift lines 77-85).
     */
    fun decrypt(crypto: Libre3DataPlaneCrypto, characteristic: String, frame: Libre3DataFrame): Libre3DecryptedPacket {
        val kind = preferredKind(characteristic)
        if (kind != null) {
            try {
                val plaintext = crypto.decrypt(frame.encrypted, frame.sequenceNumber, kind)
                return Libre3DecryptedPacket(kind, plaintext)
            } catch (e: Libre3CryptoException) {
                // The preferred kind failed. The fallback below tries the other kinds.
            }
        }
        return crypto.decryptTryingAllKinds(frame.encrypted, frame.sequenceNumber)
    }
}
