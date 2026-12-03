// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.keymaterial

import android.content.Context
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterial

/** Installs the bundled assets as the key-material source. Runs before any session (D35). */
object Libre3KeyMaterialInstaller {
    /** The bundled material is fixed. This flavour offers no import. */
    val importAvailable: Boolean = false

    fun install(context: Context) {
        Libre3KeyMaterial.source = Libre3AssetKeyMaterialSource(context.assets)
    }

    fun state(context: Context): Libre3KeyMaterialState = Libre3KeyMaterialState.BUNDLED

    /** The bundled material is fixed. This flavour never copies from the provider app. */
    @Suppress("UNUSED_PARAMETER")
    fun copyFromProvider(context: Context): Libre3ImportResult? = null
}
