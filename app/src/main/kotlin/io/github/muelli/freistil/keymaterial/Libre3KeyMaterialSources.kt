// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.keymaterial

import android.content.Context
import android.content.res.AssetManager
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterialSource
import java.io.File
import java.io.IOException

// Only plain file names pass. Paths and special names are refused.
private fun isValidName(name: String): Boolean =
    name.isNotEmpty() && name != "." && name != ".." && !name.contains('/') && !name.contains('\\')

/** Reads key material files from a folder on the device. */
class Libre3FileKeyMaterialSource(private val folder: File) : Libre3KeyMaterialSource {
    override fun read(name: String): ByteArray? =
        if (has(name)) File(folder, name).readBytes() else null

    override fun has(name: String): Boolean =
        isValidName(name) && File(folder, name).isFile
}

/** Reads key material files from the assets folder keymaterial/. */
class Libre3AssetKeyMaterialSource(private val assets: AssetManager) : Libre3KeyMaterialSource {
    override fun read(name: String): ByteArray? {
        if (!isValidName(name)) return null
        return try {
            assets.open("keymaterial/$name").use { it.readBytes() }
        } catch (e: IOException) {
            null
        }
    }

    override fun has(name: String): Boolean = read(name) != null
}

/** Folders that hold key material. */
object Libre3KeyMaterialFolders {
    /** The folder the user import writes to. */
    fun importFolder(context: Context): File = File(context.filesDir, "keymaterial")
}
