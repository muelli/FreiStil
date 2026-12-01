// SPDX-License-Identifier: AGPL-3.0-or-later
// Lead's tests for the ported sensor store (WP11a). The base has no tests for it; these check the
// rules its comments state: a stable receiver ID, write-then-ready, keys dropped on a new serial.
package io.github.muelli.freistil.protocol.identity

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class Libre3SensorStoreTest {

    /** In-memory prefs. [failWrites] makes every editAndWait report a failed write. */
    private class MemoryPrefs(var failWrites: Boolean = false) : Libre3SensorPrefs {
        val values = mutableMapOf<String, Any>()
        override fun getString(key: String) = values[key] as String?
        override fun getInt(key: String, defaultValue: Int) = values[key] as Int? ?: defaultValue
        override fun getLong(key: String, defaultValue: Long) = values[key] as Long? ?: defaultValue
        override fun getBoolean(key: String, defaultValue: Boolean) = values[key] as Boolean? ?: defaultValue
        override fun editAndWait(block: Libre3SensorPrefs.Editor.() -> Unit): Boolean {
            if (failWrites) return false
            edit(block)
            return true
        }
        override fun edit(block: Libre3SensorPrefs.Editor.() -> Unit) {
            object : Libre3SensorPrefs.Editor {
                override fun putString(key: String, value: String?) { if (value == null) values.remove(key) else values[key] = value }
                override fun putInt(key: String, value: Int) { values[key] = value }
                override fun putLong(key: String, value: Long) { values[key] = value }
                override fun putBoolean(key: String, value: Boolean) { values[key] = value }
                override fun remove(key: String) { values.remove(key) }
                override fun clear() { values.clear() }
            }.block()
        }
    }

    private fun identity(serial: String = "3RRC989AQQ") = Libre3SensorIdentity(
        serialNumber = serial,
        bleAddress = "AA:BB:CC:DD:EE:FF",
        blePin = byteArrayOf(1, 2, 3, 4),
        receiverId = 42,
        generation = 0,
        warmupMinutes = 60,
        wearDurationMinutes = 20160,
        activatedAtMs = 1_000_000L,
    )

    @Test
    fun theReceiverIdIsCreatedOnceAndThenStable() {
        val prefs = MemoryPrefs()
        val first = Libre3SensorStore(prefs).receiverId()
        assertThat(Libre3SensorStore(prefs).receiverId()).isEqualTo(first)
    }

    @Test
    fun aReceiverIdThatCannotBeStoredIsNeverHandedOut() {
        assertThrows<IllegalStateException> { Libre3SensorStore(MemoryPrefs(failWrites = true)).receiverId() }
    }

    @Test
    fun aSavedIdentityReadsBack() {
        val store = Libre3SensorStore(MemoryPrefs())
        assertThat(store.loadIdentity()).isNull()
        assertThat(store.saveIdentityAndWait(identity())).isTrue()
        val loaded = store.loadIdentity()!!
        assertThat(loaded.serialNumber).isEqualTo("3RRC989AQQ")
        assertThat(loaded.bleAddress).isEqualTo("AA:BB:CC:DD:EE:FF")
        assertThat(loaded.blePin.toList()).containsExactly(1.toByte(), 2.toByte(), 3.toByte(), 4.toByte()).inOrder()
        assertThat(loaded.activatedAtMs).isEqualTo(1_000_000L)
        assertThat(store.isReadyForBle()).isTrue()
    }

    @Test
    fun aFailedIdentityWriteIsReported() {
        val prefs = MemoryPrefs(failWrites = true)
        assertThat(Libre3SensorStore(prefs).saveIdentityAndWait(identity())).isFalse()
    }

    @Test
    fun keysOfTheSameSensorSurviveAnotherScan() {
        val store = Libre3SensorStore(MemoryPrefs())
        store.saveIdentityAndWait(identity())
        assertThat(store.savePhase5RawKeyAndWait(ByteArray(16) { 7 })).isTrue()
        store.saveSessionKeys(ByteArray(16) { 8 }, ByteArray(8) { 9 })
        store.saveIdentityAndWait(identity())
        val keys = store.loadSessionKeys()
        assertThat(keys.phase5RawKey!!.size).isEqualTo(16)
        assertThat(keys.kEnc!!.size).isEqualTo(16)
        assertThat(keys.ivEnc!!.size).isEqualTo(8)
    }

    @Test
    fun aNewSerialDropsTheOldSensorsKeys() {
        val store = Libre3SensorStore(MemoryPrefs())
        store.saveIdentityAndWait(identity("OLD0000001"))
        store.savePhase5RawKeyAndWait(ByteArray(16) { 7 })
        store.saveSessionKeys(ByteArray(16) { 8 }, ByteArray(8) { 9 })
        store.saveIdentityAndWait(identity("NEW0000002"))
        val keys = store.loadSessionKeys()
        assertThat(keys.phase5RawKey).isNull()
        assertThat(keys.kEnc).isNull()
        assertThat(keys.ivEnc).isNull()
    }

    @Test
    fun thePairingKeyCanBeDroppedAgain() {
        val store = Libre3SensorStore(MemoryPrefs())
        store.saveIdentityAndWait(identity())
        store.savePhase5RawKeyAndWait(ByteArray(16) { 7 })
        assertThat(store.clearPhase5RawKeyAndWait()).isTrue()
        assertThat(store.loadSessionKeys().phase5RawKey).isNull()
    }

    @Test
    fun keysOfTheWrongSizeAreNotLoaded() {
        val store = Libre3SensorStore(MemoryPrefs())
        store.saveIdentityAndWait(identity())
        store.savePhase5RawKeyAndWait(ByteArray(15))
        assertThat(store.loadSessionKeys().phase5RawKey).isNull()
    }
}
