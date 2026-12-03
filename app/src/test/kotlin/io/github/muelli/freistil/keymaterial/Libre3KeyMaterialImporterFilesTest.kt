// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP22b, rule 3). Read-only for the implementing worker.
// D64: the provider app gives the files one by one. The same hash checks and save as the ZIP import.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Libre3KeyMaterialImporterFilesTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val scalarName = "static_scalar.bin"
    private val tables = mapOf(
        "a_table.bin" to ByteArray(300) { it.toByte() },
        "b_table.bin" to ByteArray(40) { (it * 7).toByte() },
        "phone_cert_162b.bin" to ByteArray(162) { (255 - it).toByte() },
    )
    private val scalar = ByteArray(32) { (it + 1).toByte() }
    private val all = tables + (scalarName to scalar)

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private val manifest = Libre3KeyMaterialManifest(tables.mapValues { sha256(it.value) }, sha256(scalar))

    private lateinit var folder: File

    // Records the names asked for and whether every stream was closed.
    private val asked = mutableListOf<String>()
    private val streams = mutableListOf<TrackedStream>()

    private class TrackedStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var closed = false
        override fun close() {
            closed = true
            super.close()
        }
    }

    private fun opener(files: Map<String, ByteArray>): (String) -> InputStream? = { name ->
        asked += name
        files[name]?.let { bytes -> TrackedStream(bytes).also { streams += it } }
    }

    private fun importer(maxEntryBytes: Long = 4L * 1024 * 1024) =
        Libre3KeyMaterialImporter(manifest, folder, maxEntryBytes)

    @Before
    fun setUp() {
        folder = File(temp.root, "keymaterial")
    }

    @Test
    fun allFilesGiveDoneAndAreSaved() {
        val result = importer().importFiles(opener(all))
        assertThat(result).isEqualTo(Libre3ImportResult.Done)
        all.forEach { (name, bytes) -> assertThat(File(folder, name).readBytes()).isEqualTo(bytes) }
        assertThat(folder.list()!!.toSet()).isEqualTo(all.keys)
    }

    @Test
    fun onlyManifestNamesAreAskedForEachOnce() {
        importer().importFiles(opener(all))
        assertThat(asked).containsExactlyElementsIn(manifest.names)
    }

    @Test
    fun everyStreamIsClosed() {
        importer().importFiles(opener(all))
        assertThat(streams).isNotEmpty()
        assertThat(streams.all { it.closed }).isTrue()
    }

    @Test
    fun anAbsentFileIsMissing() {
        val result = importer().importFiles(opener(all - "b_table.bin"))
        assertThat(result).isEqualTo(Libre3ImportResult.Missing(listOf("b_table.bin")))
        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun aStreamThatFailsCountsAsMissing() {
        val failing: (String) -> InputStream? = { name ->
            if (name == scalarName) {
                object : InputStream() {
                    override fun read(): Int = throw IOException("gone")
                }
            } else {
                all[name]?.let { ByteArrayInputStream(it) }
            }
        }
        val result = importer().importFiles(failing)
        assertThat(result).isEqualTo(Libre3ImportResult.Missing(listOf(scalarName)))
        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun anOpenThatThrowsCountsAsMissing() {
        val throwing: (String) -> InputStream? = { name ->
            if (name == "a_table.bin") throw IOException("no provider") else all[name]?.let { ByteArrayInputStream(it) }
        }
        val result = importer().importFiles(throwing)
        assertThat(result).isEqualTo(Libre3ImportResult.Missing(listOf("a_table.bin")))
    }

    @Test
    fun aWrongFileIsAMismatchAndIsReportedBeforeMissing() {
        val files = all + ("a_table.bin" to ByteArray(300)) - "b_table.bin"
        val result = importer().importFiles(opener(files))
        assertThat(result).isEqualTo(Libre3ImportResult.Mismatch(listOf("a_table.bin")))
        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun namesInResultsAreSorted() {
        val result = importer().importFiles(opener(mapOf("a_table.bin" to tables.getValue("a_table.bin"))))
        assertThat(result).isEqualTo(Libre3ImportResult.Missing(listOf("b_table.bin", "phone_cert_162b.bin", scalarName)))
    }

    @Test
    fun aTooLargeFileIsRefusedAndNothingIsSaved() {
        val result = importer(maxEntryBytes = 200).importFiles(opener(all))
        assertThat(result).isEqualTo(Libre3ImportResult.TooLarge)
        assertThat(folder.exists()).isFalse()
        assertThat(streams.all { it.closed }).isTrue()
    }

    @Test
    fun aFailedCopyKeepsTheEarlierImport() {
        assertThat(importer().importFiles(opener(all))).isEqualTo(Libre3ImportResult.Done)
        val result = importer().importFiles(opener(all + (scalarName to ByteArray(32))))
        assertThat(result).isEqualTo(Libre3ImportResult.Mismatch(listOf(scalarName)))
        assertThat(File(folder, scalarName).readBytes()).isEqualTo(scalar)
    }

    @Test
    fun noWorkingFolderStaysBehind() {
        importer().importFiles(opener(all))
        assertThat(temp.root.list()!!.toList()).containsExactly("keymaterial")
    }
}
