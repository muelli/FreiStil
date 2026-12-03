// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP22a). The worker fills in the bodies.
package io.github.muelli.freistil.keyprovider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor

/**
 * Serves the key material from the assets folder keymaterial/ (D64). Read only.
 * content://AUTHORITY/<name> gives the file <name>. Only names in that folder are served.
 */
class Libre3KeyProvider : ContentProvider() {

    override fun onCreate(): Boolean = TODO()

    /** Mode "r" only. Copies the asset to a temp file, opens it, deletes the file. */
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = TODO()

    /** "application/octet-stream" for a served name, else null. */
    override fun getType(uri: Uri): String? = TODO()

    /** No table. Always null. */
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = TODO()

    override fun insert(uri: Uri, values: ContentValues?): Uri? = TODO()

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = TODO()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = TODO()

    companion object {
        const val AUTHORITY = "io.github.muelli.freistil.keyprovider"
    }
}
