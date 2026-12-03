// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.keymaterial

import android.content.Context
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterial
import java.io.File

/** Installs the import folder as the key-material source. Runs before any session (D35). */
object Libre3KeyMaterialInstaller {
    /** The user imports the material from a ZIP file. */
    val importAvailable: Boolean = true

    fun install(context: Context) {
        Libre3KeyMaterial.source = Libre3FileKeyMaterialSource(Libre3KeyMaterialFolders.importFolder(context))
    }

    /** Imported only when every expected file is in the import folder. */
    fun state(context: Context): Libre3KeyMaterialState {
        val folder = Libre3KeyMaterialFolders.importFolder(context)
        val names = Libre3KeyMaterialManifest.load(context.assets).names
        val complete = names.all { File(folder, it).isFile }
        return if (complete) Libre3KeyMaterialState.IMPORTED else Libre3KeyMaterialState.MISSING
    }

    /**
     * Copies from the provider app when no material is present and the provider is installed (D64).
     * Null when no copy applies. Blocks while it reads. Call it off the main thread.
     */
    fun copyFromProvider(context: Context): Libre3ImportResult? {
        if (state(context) != Libre3KeyMaterialState.MISSING) return null
        if (!Libre3KeyProviderSource.isInstalled(context)) return null
        val manifest = Libre3KeyMaterialManifest.load(context.assets)
        val importer = Libre3KeyMaterialImporter(manifest, Libre3KeyMaterialFolders.importFolder(context))
        return importer.importFiles { Libre3KeyProviderSource.open(context, it) }
    }
}
