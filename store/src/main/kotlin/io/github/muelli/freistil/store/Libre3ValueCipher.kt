// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store

/** Encrypts the string values the sensor store writes to disk. */
interface Libre3ValueCipher {
    fun encrypt(plain: String): String
    /** The plain text, or null when [stored] cannot be decrypted. Never throws. */
    fun decrypt(stored: String): String?
}
