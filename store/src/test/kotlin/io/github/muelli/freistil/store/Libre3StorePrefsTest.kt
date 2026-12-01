// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP11b, rule 3). Read-only for the implementing worker.
// Robolectric has no Android Keystore, so these tests use a fake cipher. The Keystore cipher itself
// is checked on a phone (WP14).
package io.github.muelli.freistil.store

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.identity.Libre3SensorStore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Base64

@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
@RunWith(RobolectricTestRunner::class)
class Libre3StorePrefsTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    /** Reversible, clearly not plain text. Returns null for anything it did not write. */
    private object FakeCipher : Libre3ValueCipher {
        override fun encrypt(plain: String): String = "fake:" + Base64.getEncoder().encodeToString(plain.reversed().toByteArray())
        override fun decrypt(stored: String): String? =
            if (!stored.startsWith("fake:")) null
            else String(Base64.getDecoder().decode(stored.removePrefix("fake:"))).reversed()
    }

    private fun raw(file: String) = context.getSharedPreferences(file, Context.MODE_PRIVATE)

    @Test
    fun androidPrefsWriteAndReadBack() {
        val prefs = Libre3SensorPrefsAndroid(context, "t1")
        assertThat(prefs.editAndWait { putString("a", "x"); putInt("b", 5); putLong("c", 6L); putBoolean("d", true) }).isTrue()
        assertThat(prefs.getString("a")).isEqualTo("x")
        assertThat(prefs.getInt("b", 0)).isEqualTo(5)
        assertThat(prefs.getLong("c", 0L)).isEqualTo(6L)
        assertThat(prefs.getBoolean("d", false)).isTrue()
        prefs.editAndWait { putString("a", null) }
        assertThat(prefs.getString("a")).isNull()
    }

    @Test
    fun stringsAreEncryptedOnDiskAndReadBackPlain() {
        val prefs = Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, "t2"), FakeCipher)
        prefs.editAndWait { putString("pin", "AQIDBA==") }
        assertThat(raw("t2").getString("pin", null)).isNotEqualTo("AQIDBA==")
        assertThat(prefs.getString("pin")).isEqualTo("AQIDBA==")
    }

    @Test
    fun numbersPassThrough() {
        val prefs = Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, "t3"), FakeCipher)
        prefs.editAndWait { putInt("n", 7); putLong("l", 8L); putBoolean("b", true) }
        assertThat(raw("t3").getInt("n", 0)).isEqualTo(7)
        assertThat(prefs.getInt("n", 0)).isEqualTo(7)
        assertThat(prefs.getLong("l", 0L)).isEqualTo(8L)
        assertThat(prefs.getBoolean("b", false)).isTrue()
    }

    @Test
    fun aValueThatDoesNotDecryptReadsAsMissing() {
        raw("t4").edit().putString("pin", "not written by the cipher").commit()
        val prefs = Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, "t4"), FakeCipher)
        assertThat(prefs.getString("pin")).isNull()
    }

    @Test
    fun aNullStringRemovesTheKey() {
        val prefs = Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, "t5"), FakeCipher)
        prefs.editAndWait { putString("k", "v") }
        prefs.editAndWait { putString("k", null) }
        assertThat(raw("t5").contains("k")).isFalse()
    }

    @Test
    fun theSensorStoreKeepsNoPlainSecretsOnDisk() {
        val store = Libre3SensorStore(Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, "t6"), FakeCipher))
        val pin = byteArrayOf(0x11, 0x22, 0x33, 0x44)
        store.saveIdentityAndWait(
            Libre3SensorIdentity("3RRC989AQQ", "AA:BB:CC:DD:EE:FF", pin, 42, 0, 60, 20160, 1_000_000L),
        )
        store.savePhase5RawKeyAndWait(ByteArray(16) { 0x5A })
        val onDisk = raw("t6").all.values.joinToString(" ") { it.toString() }
        assertThat(onDisk).doesNotContain("3RRC989AQQ")
        assertThat(onDisk).doesNotContain("AA:BB:CC:DD:EE:FF")
        assertThat(onDisk).doesNotContain(kotlin.io.encoding.Base64.encode(pin))
        assertThat(onDisk).doesNotContain(kotlin.io.encoding.Base64.encode(ByteArray(16) { 0x5A }))
        val loaded = store.loadIdentity()!!
        assertThat(loaded.blePin.toList()).isEqualTo(pin.toList())
        assertThat(store.loadSessionKeys().phase5RawKey!!.size).isEqualTo(16)
    }

    @Test
    fun theProductionStoreUsesTheBaseFileName() {
        assertThat(Libre3StoreFactory.FILE_NAME).isEqualTo(Libre3SensorStore.prefsFileName())
    }
}
