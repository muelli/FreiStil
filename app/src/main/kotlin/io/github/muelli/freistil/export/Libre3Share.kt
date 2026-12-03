// SPDX-License-Identifier: AGPL-3.0-or-later
// Share sheet files of D72.
package io.github.muelli.freistil.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import java.io.File

/** Files for the share sheet. They live in cacheDir/share/, which the FileProvider serves. */
object Libre3Share {
    const val FOLDER = "share"

    /** The FileProvider authority of the manifest: "<package name>.share". */
    fun authority(context: Context): String = context.packageName + ".share"

    /**
     * A new file cacheDir/share/[name] for one share. Creates the folder.
     * Deletes the files of earlier shares first, so old data does not pile up.
     */
    fun file(context: Context, name: String): File {
        // Old shares hold personal data. Remove them before a new one starts.
        val folder = File(context.cacheDir, FOLDER)
        folder.listFiles()?.forEach { it.delete() }
        folder.mkdirs()
        return File(folder, name)
    }

    /**
     * The share sheet for [file]: ACTION_CHOOSER around ACTION_SEND with [mimeType],
     * EXTRA_STREAM and ClipData set to the content URI, and FLAG_GRANT_READ_URI_PERMISSION.
     */
    fun intent(context: Context, file: File, mimeType: String): Intent {
        // The provider gives a content URI. A plain file URI would leak the path.
        val uri = androidx.core.content.FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            // The chooser passes the read grant on through ClipData only.
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, null)
    }
}
