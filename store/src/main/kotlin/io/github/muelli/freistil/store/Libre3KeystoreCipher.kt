// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.muelli.freistil.protocol.identity.Libre3SensorStore
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-256-GCM with a key kept in the Android Keystore. The key never leaves the Keystore. */
class Libre3KeystoreCipher(private val alias: String = DEFAULT_ALIAS) : Libre3ValueCipher {

    // A new random IV is made for each value. It is stored in front of the ciphertext.
    override fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val out = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(out)
    }

    // Any value that does not decode or verify reads as null.
    override fun decrypt(stored: String): String? {
        if (!stored.startsWith(PREFIX)) return null
        return try {
            val bytes = Base64.getDecoder().decode(stored.removePrefix(PREFIX))
            val iv = bytes.copyOfRange(0, IV_SIZE)
            val ciphertext = bytes.copyOfRange(IV_SIZE, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    // Loads the key from the Keystore. Creates it on first use.
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (store.containsAlias(alias)) {
            return store.getKey(alias, null) as SecretKey
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        const val DEFAULT_ALIAS = "freistil_store_v1"
        const val PREFIX = "v1:"
        private const val IV_SIZE = 12
        private const val TAG_BITS = 128
    }
}

/** Builds the sensor store of the app: the base file name, every string encrypted with the Keystore. */
object Libre3StoreFactory {
    val FILE_NAME: String = Libre3SensorStore.prefsFileName()
    fun sensorStore(context: Context, cipher: Libre3ValueCipher = Libre3KeystoreCipher()): Libre3SensorStore =
        Libre3SensorStore(Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, FILE_NAME), cipher))
}
