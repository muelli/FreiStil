// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Lines 13-76 of AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/commonMain/kotlin/app/aaps/plugins/libre3/identity/Libre3SensorStore.kt, unchanged.
// The store that implements them uses AndroidAPS types; :store implements them for FreiStil (WP11).
package io.github.muelli.freistil.protocol.identity

/**
 * The small part of the store that the NFC step needs.
 *
 * It exists so the NFC flow can be unit tested with a simple fake, without an Android context and
 * without touching a real settings file.
 */
interface Libre3IdentityStore {

    /** Identifier of this phone, created once per install. */
    fun receiverId(): Int

    /**
     * Writes the sensor and waits for the write to reach the disk.
     *
     * @return true only when the write really finished.
     */
    fun saveIdentityAndWait(identity: Libre3SensorIdentity): Boolean
}

/**
 * The part of the store that one Bluetooth session needs.
 *
 * It exists for the same reason as [Libre3IdentityStore]: so the whole session, including the
 * rule that a first pairing must store its key before it may report success, can be unit tested
 * with a simple fake and no Android context.
 */
interface Libre3SessionStore {

    /**
     * The sensor this phone last took over, or null when there is none.
     *
     * An implementation must only ever return a sensor whose PIN write really finished. The
     * session leans on that: it treats "a sensor is stored" as "its PIN is safely on the disk",
     * and no connect may start before that write has landed. An
     * implementation that returned a half written sensor would break that rule silently.
     */
    fun loadIdentity(): Libre3SensorIdentity?

    /** The keys of that sensor. Any of them may be missing. */
    fun loadSessionKeys(): Libre3SessionKeys

    /**
     * Writes the pairing key of a first pairing and waits for it to reach the disk.
     *
     * @return true only when the write really finished. A false here must fail the pairing: a
     *   sensor that is paired but whose key was not written can never be reconnected to.
     */
    fun savePhase5RawKeyAndWait(phase5RawKey: ByteArray): Boolean

    /**
     * Drops the stored pairing key and waits for that to reach the disk.
     *
     * Only for the one case where the key is known to be worthless: the sensor refused our Phase 5
     * answer, so it never authorised this phone and never learned this key. Keeping it would make
     * every later attempt take the short reconnect path with a key the sensor does not have, which
     * can only fail, and the driver would then ask for an NFC scan that cannot help either.
     *
     * @return true only when the change really finished.
     */
    fun clearPhase5RawKeyAndWait(): Boolean

    /** Stores the keys of the session that just started. */
    fun saveSessionKeys(kEnc: ByteArray, ivEnc: ByteArray)
}
