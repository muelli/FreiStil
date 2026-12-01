// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d: crypto/Libre3StandardAes.kt (commonMain) merged with crypto/Libre3StandardAesAndroid.kt (androidMain); expect/actual removed.
package io.github.muelli.freistil.protocol.crypto

import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * One ordinary AES-128 block maker, built from [key] by the platform this driver runs on.
 *
 * This is the only part of the glucose data plane that is platform specific. The CCM rule around
 * it - the nonce, the counter, the tag - is shared code, so platforms cannot drift on
 * anything but the block itself, and a block is a fixed answer that golden vectors can check.
 *
 * It must be plain AES with no padding and no chaining: 16 bytes in, 16 bytes out, the same answer
 * every time. The sensor's own table driven block maker is a different thing and lives in
 * `Libre3LibAes`; the two planes must never be mixed.
 *
 * Android block maker, the same `javax.crypto` call the driver has always made.
 *
 * A fresh `Cipher` per block is kept on purpose: that is what the code did before this moved to
 * shared code, and a block maker that reused one object would change when it throws.
 *
 * @param key 16 bytes. The caller has already checked the size.
 */
internal fun libre3StandardAesBlock(key: ByteArray): Libre3AesBlock {
    val keySpec = SecretKeySpec(key, "AES")
    return Libre3AesBlock { input ->
        require(input.size == AES_BLOCK_SIZE) { "an AES block is 16 bytes" }
        // No padding, one block at a time: this is the raw block maker that CCM needs.
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        cipher.doFinal(input)
    }
}

/** 16 bytes, the size of one AES block. */
private const val AES_BLOCK_SIZE = 16
