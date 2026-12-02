// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/androidMain/kotlin/app/aaps/plugins/libre3/Libre3AndroidPlatform.kt:
// package and imports changed; the prefs are encrypted with a Keystore key (D40).
package io.github.muelli.freistil.service

import android.content.Context
import io.github.muelli.freistil.protocol.Libre3CgmDriver
import io.github.muelli.freistil.protocol.Libre3Platform
import io.github.muelli.freistil.protocol.gatt.Libre3GattClient
import io.github.muelli.freistil.protocol.identity.Libre3SensorPrefs
import io.github.muelli.freistil.store.Libre3EncryptedPrefs
import io.github.muelli.freistil.store.Libre3KeystoreCipher
import io.github.muelli.freistil.store.Libre3SensorPrefsAndroid
import io.github.muelli.freistil.store.Libre3ValueCipher
import io.github.muelli.freistil.transport.gatt.Libre3GattClientAndroid

/**
 * [Libre3Platform] on Android: the same two pieces the driver used to build from a `Context`
 * itself, now built here so the driver no longer knows what a `Context` is.
 */
class Libre3AndroidPlatform(
    context: Context,
    private val cipher: Libre3ValueCipher = Libre3KeystoreCipher(),
) : Libre3Platform {

    private val appContext: Context = context.applicationContext

    override fun sensorPrefs(fileName: String): Libre3SensorPrefs =
        Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(appContext, fileName), cipher)

    override fun gattClient(): Libre3GattClient = Libre3GattClientAndroid(appContext)
}

/**
 * Attach an Android host to a driver.
 *
 * Kept so the screens and the plugin still read the way they always did. It is an extension, not a
 * method on [Libre3CgmDriver], because a `Context` has no place in a contract that is shared
 * code.
 */
fun Libre3CgmDriver.setContext(context: Context) {
    attach(Libre3AndroidPlatform(context))
}
