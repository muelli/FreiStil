// SPDX-License-Identifier: AGPL-3.0-or-later
// The key-material provider of D64. Read only.
package io.github.muelli.freistil.keyprovider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Serves the key material from the assets folder keymaterial/ (D64). Read only.
 * content://AUTHORITY/<name> gives the file <name>. Only names in that folder are served.
 */
class Libre3KeyProvider : ContentProvider() {

    // The provider does no work at start. Assets are read per request.
    override fun onCreate(): Boolean = true

    /** Mode "r" only. Copies the asset to a temp file, opens it, deletes the file. */
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        // Refuse write modes before any other check.
        if (mode != "r") throw SecurityException("Read only: $mode")
        val name = servedName(uri) ?: throw FileNotFoundException("Not served: $uri")
        val ctx = checkNotNull(context) { "No context" }
        val temp = File.createTempFile("keymaterial", ".bin", ctx.cacheDir)
        try {
            // ParcelFileDescriptor.open needs a file on disk.
            ctx.assets.open("$ASSET_DIR/$name").use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            // Linux keeps the open descriptor readable after the delete below.
            return ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
        } finally {
            // No copy may stay on disk, even when a step fails.
            temp.delete()
        }
    }

    /** "application/octet-stream" for a served name, else null. */
    override fun getType(uri: Uri): String? =
        if (servedName(uri) != null) "application/octet-stream" else null

    /** No table. Always null. */
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    // The provider never changes data. Clients cannot write.
    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read only")

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read only")

    /** Returns the name if the URI has one segment that is an asset name. */
    private fun servedName(uri: Uri): String? {
        val segments = uri.pathSegments
        if (segments.size != 1) return null
        val name = segments[0]
        // Only names listed in the assets folder count. This rejects "." and "..".
        val names = context?.assets?.list(ASSET_DIR).orEmpty()
        return if (name in names) name else null
    }

    companion object {
        const val AUTHORITY = "io.github.muelli.freistil.keyprovider"
        private const val ASSET_DIR = "keymaterial"
    }
}
