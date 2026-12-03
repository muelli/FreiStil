// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP22b). Test double for the provider app of D64.
package io.github.muelli.freistil.keymaterial

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException
import java.util.regex.Pattern
import org.junit.Assume.assumeTrue
import org.robolectric.Robolectric

/** Serves [files] like the real provider. Counts every open. */
class FakeKeyProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        opens++
        val bytes = uri.pathSegments.singleOrNull()?.let { files[it] } ?: throw FileNotFoundException(uri.toString())
        val temp = File.createTempFile("fake", ".bin")
        try {
            temp.writeBytes(bytes)
            return ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
        } finally {
            temp.delete()
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?): Int = 0
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY = "io.github.muelli.freistil.keyprovider"

        var files: Map<String, ByteArray> = emptyMap()
        var opens = 0

        /** Registers the fake under the provider authority, serving [served]. */
        fun install(served: Map<String, ByteArray>) {
            files = served
            opens = 0
            Robolectric.buildContentProvider(FakeKeyProvider::class.java).create(AUTHORITY)
        }

        /**
         * The real 37 files from the keymaterial submodule. The test runs in the app folder.
         * Without the submodule (screenshot job, F-Droid) the calling test is skipped.
         */
        fun realMaterial(manifestNames: Set<String>): Map<String, ByteArray> {
            val root = File("../keymaterial/Sources/LibreCRKit")
            assumeTrue("keymaterial submodule absent", root.isDirectory)
            val tables = manifestNames.filter { it != "static_scalar.bin" }
                .associateWith { File(root, "Resources/RuntimeTables/$it").readBytes() }
            // The scalar is a Swift array literal: LibreCRKit@a86b92f PhoneCert.swift:95-100.
            val swift = File(root, "Pairing/PhoneCert.swift").readText()
            val m = Pattern.compile("firstPairIndex1Prefix: \\[UInt8] = \\[(.*?)]", Pattern.DOTALL).matcher(swift)
            check(m.find())
            val scalar = Regex("0x([0-9a-fA-F]{2})").findAll(m.group(1)!!)
                .map { it.groupValues[1].toInt(16).toByte() }.toList().toByteArray()
            return tables + ("static_scalar.bin" to scalar)
        }
    }
}
