// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store

import io.github.muelli.freistil.protocol.identity.Libre3SensorPrefs

/**
 * Every string value is encrypted before it reaches disk.
 * Numbers are not secret and pass through.
 */
class Libre3EncryptedPrefs(private val inner: Libre3SensorPrefs, private val cipher: Libre3ValueCipher) : Libre3SensorPrefs {

    override fun getString(key: String): String? = inner.getString(key)?.let { cipher.decrypt(it) }

    override fun getInt(key: String, defaultValue: Int): Int = inner.getInt(key, defaultValue)

    override fun getLong(key: String, defaultValue: Long): Long = inner.getLong(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = inner.getBoolean(key, defaultValue)

    override fun editAndWait(block: Libre3SensorPrefs.Editor.() -> Unit): Boolean =
        inner.editAndWait { EncryptingEditor(this, cipher).block() }

    override fun edit(block: Libre3SensorPrefs.Editor.() -> Unit) {
        inner.edit { EncryptingEditor(this, cipher).block() }
    }

    private class EncryptingEditor(
        private val editor: Libre3SensorPrefs.Editor,
        private val cipher: Libre3ValueCipher,
    ) : Libre3SensorPrefs.Editor {

        // A null value stays null, so the key is removed.
        override fun putString(key: String, value: String?) {
            editor.putString(key, value?.let { cipher.encrypt(it) })
        }

        override fun putInt(key: String, value: Int) {
            editor.putInt(key, value)
        }

        override fun putLong(key: String, value: Long) {
            editor.putLong(key, value)
        }

        override fun putBoolean(key: String, value: Boolean) {
            editor.putBoolean(key, value)
        }

        override fun remove(key: String) {
            editor.remove(key)
        }

        override fun clear() {
            editor.clear()
        }
    }
}
