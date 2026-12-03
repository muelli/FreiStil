// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP22b): the boundary to the provider app of D64.
package io.github.muelli.freistil.keymaterial

import android.content.Context
import android.net.Uri
import java.io.FileNotFoundException
import java.io.InputStream

/** Reads files from the key-material provider app (D64). Integrity comes from the importer. */
object Libre3KeyProviderSource {
    // Same value as Libre3KeyProvider.AUTHORITY in :keyprovider. An app module cannot depend on another.
    const val AUTHORITY = "io.github.muelli.freistil.keyprovider"

    /** True when a provider answers on [AUTHORITY]. The manifest queries entry makes it visible. */
    fun isInstalled(context: Context): Boolean =
        context.contentResolver.acquireContentProviderClient(AUTHORITY)?.use { true } ?: false

    /** The stream for one file, or null when the provider does not have it. */
    fun open(context: Context, name: String): InputStream? {
        val uri = Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(name).build()
        return try {
            context.contentResolver.openInputStream(uri)
        } catch (e: FileNotFoundException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }
}
