// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP24b, D72). The worker fills in the bodies.
package io.github.muelli.freistil.export

import android.content.Context
import android.content.Intent
import java.io.File

/** Files for the share sheet. They live in cacheDir/share/, which the FileProvider serves. */
object Libre3Share {
    const val FOLDER = "share"

    /** The FileProvider authority of the manifest: "<package name>.share". */
    fun authority(context: Context): String = TODO()

    /**
     * A new file cacheDir/share/[name] for one share. Creates the folder.
     * Deletes the files of earlier shares first, so old data does not pile up.
     */
    fun file(context: Context, name: String): File = TODO()

    /**
     * The share sheet for [file]: ACTION_CHOOSER around ACTION_SEND with [mimeType],
     * EXTRA_STREAM and ClipData set to the content URI, and FLAG_GRANT_READ_URI_PERMISSION.
     */
    fun intent(context: Context, file: File, mimeType: String): Intent = TODO()
}
