// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/commonMain/kotlin/app/aaps/plugins/libre3/session/Libre3PairingBlocks.kt
// Mechanical port: app.aaps.plugins.libre3 renamed to io.github.muelli.freistil.protocol; em-dashes made hyphens; nothing else changed.
package io.github.muelli.freistil.protocol.session

import io.github.muelli.freistil.protocol.crypto.Libre3LibAes
import io.github.muelli.freistil.protocol.crypto.Libre3RuntimeTables

/**
 * Builds the block maker that the pairing messages use.
 *
 * This is **not** the ordinary AES of the phone. The pairing messages are protected by a table
 * driven routine of the sensor maker, and the tables for it ship with the app. Mixing the two
 * planes is a safety rule of this project: the glucose data uses ordinary AES, the pairing does
 * not, and a message built with the wrong one is simply refused by the other side.
 */
object Libre3PairingBlocks {

    fun factory(): Libre3PairingBlockFactory = Libre3PairingBlockFactory { phase5RawKey ->
        Libre3LibAes.blockMaker(phase5RawKey)
    }

    /** True when the tables this needs really ship with the build. */
    val isAvailable: Boolean get() = Libre3RuntimeTables.pairingTablesPresent()
}
