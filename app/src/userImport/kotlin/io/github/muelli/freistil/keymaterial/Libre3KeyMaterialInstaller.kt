// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.keymaterial

import android.content.Context
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterial

/** Installs the import folder as the key-material source. Runs before any session (D35). */
object Libre3KeyMaterialInstaller {
    fun install(context: Context) {
        Libre3KeyMaterial.source = Libre3FileKeyMaterialSource(Libre3KeyMaterialFolders.importFolder(context))
    }
}
