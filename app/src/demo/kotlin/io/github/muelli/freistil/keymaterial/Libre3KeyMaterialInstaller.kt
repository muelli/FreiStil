// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.keymaterial

import android.content.Context

/** The demo has no sensor. It needs no key material and offers no import (D73). */
object Libre3KeyMaterialInstaller {
    /** The demo offers no import. */
    val importAvailable: Boolean = false

    /** The demo starts no session. It sets no key-material source. */
    @Suppress("UNUSED_PARAMETER")
    fun install(context: Context) {
    }

    /** The demo has no key material. The state is always missing. */
    @Suppress("UNUSED_PARAMETER")
    fun state(context: Context): Libre3KeyMaterialState = Libre3KeyMaterialState.MISSING

    /** The demo never copies from the provider app. */
    @Suppress("UNUSED_PARAMETER")
    fun copyFromProvider(context: Context): Libre3ImportResult? = null
}
