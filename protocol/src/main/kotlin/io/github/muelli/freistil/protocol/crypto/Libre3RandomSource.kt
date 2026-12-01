// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d: crypto/Libre3RandomSource.kt (commonMain) merged with crypto/Libre3RandomSourceAndroid.kt (androidMain); expect/actual removed.
package io.github.muelli.freistil.protocol.crypto

import java.security.SecureRandom

/**
 * Where the driver's random bytes come from.
 *
 * `java.security.SecureRandom` is JVM only, which is the only reason this exists. A test passes a
 * fixed source so a pairing can be replayed; production always passes the platform's own secure
 * random, see [Libre3RandomSource.secure].
 */
fun interface Libre3RandomSource {

    /** Fills the whole array with random bytes. */
    fun nextBytes(out: ByteArray)

    companion object {

        /** The platform's own secure random. */
        fun secure(): Libre3RandomSource = libre3SecureRandom()
    }
}

/**
 * The platform's own secure random.
 *
 * ⚠️ This must be a real one. The entropy drawn here becomes the phone's scalar of a first
 * pairing, so a predictable source would make the session key predictable too.
 *
 * Android secure random, the same `java.security.SecureRandom` the driver always used.
 */
internal fun libre3SecureRandom(): Libre3RandomSource {
    val random = SecureRandom()
    return Libre3RandomSource { out -> random.nextBytes(out) }
}
