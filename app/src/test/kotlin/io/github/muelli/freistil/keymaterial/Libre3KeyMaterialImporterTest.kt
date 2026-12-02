// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13a, rule 3). Read-only for the implementing worker.
// The user picks one ZIP: the LibreCRKit source ZIP or a ZIP of the prepared files. Files are found
// by name; every file must match its SHA-256 before anything is saved. The data here is fake.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Libre3KeyMaterialImporterTest {

    @get:Rule
    val temp = TemporaryFolder()

    private companion object {
        const val SCALAR = "static_scalar.bin"
        const val TABLES_DIR = "LibreCRKit-a86b92f/Sources/LibreCRKit/Resources/RuntimeTables/"
        const val PHONE_CERT_SWIFT = "LibreCRKit-a86b92f/Sources/LibreCRKit/Pairing/PhoneCert.swift"
    }

    private val tables = mapOf(
        "a_table.bin" to ByteArray(300) { it.toByte() },
        "b_table.bin" to ByteArray(40) { (it * 7).toByte() },
        "phone_cert_162b.bin" to ByteArray(162) { (255 - it).toByte() },
    )
    private val scalar = ByteArray(32) { (it + 1).toByte() }

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private val manifest = Libre3KeyMaterialManifest(tables.mapValues { sha256(it.value) }, sha256(scalar))

    private lateinit var folder: File

    @Before
    fun setUp() {
        folder = File(temp.root, "keymaterial")
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun swiftWith(bytes: ByteArray): ByteArray {
        val body = bytes.joinToString(",\n        ") { "0x%02X".format(it) }
        return (
            "enum PhoneCert {\n    static let other: [UInt8] = [0xAA, 0xBB]\n" +
                "    static let firstPairIndex1Prefix: [UInt8] = [\n        $body\n    ]\n}\n"
            ).toByteArray()
    }

    private fun prepared(): Array<Pair<String, ByteArray>> =
        (tables.map { it.key to it.value } + (SCALAR to scalar)).toTypedArray()

    private fun repository(): Array<Pair<String, ByteArray>> =
        (tables.map { TABLES_DIR + it.key to it.value } + (PHONE_CERT_SWIFT to swiftWith(scalar))).toTypedArray()

    private fun importer(maxEntryBytes: Long = 4L * 1024 * 1024) =
        Libre3KeyMaterialImporter(manifest, folder, maxEntryBytes)

    private fun run(bytes: ByteArray, maxEntryBytes: Long = 4L * 1024 * 1024) =
        importer(maxEntryBytes).import(ByteArrayInputStream(bytes))

    private fun assertSaved() {
        assertThat(folder.list()!!.toSet()).isEqualTo(tables.keys + SCALAR)
        tables.forEach { (name, bytes) -> assertThat(File(folder, name).readBytes()).isEqualTo(bytes) }
        assertThat(File(folder, SCALAR).readBytes()).isEqualTo(scalar)
    }

    @Test
    fun aZipOfThePreparedFilesIsImported() {
        assertThat(run(zip(*prepared()))).isEqualTo(Libre3ImportResult.Done)
        assertSaved()
    }

    @Test
    fun theRepositoryZipIsImportedAndTheScalarIsReadFromTheSwiftSource() {
        assertThat(run(zip(*repository()))).isEqualTo(Libre3ImportResult.Done)
        assertSaved()
    }

    @Test
    fun folderNamesInsideTheZipDoNotMatter() {
        val entries = prepared().mapIndexed { i, (name, bytes) -> "x$i/deep/er/$name" to bytes }.toTypedArray()
        assertThat(run(zip(*entries))).isEqualTo(Libre3ImportResult.Done)
        assertSaved()
    }

    @Test
    fun aCopyWithWrongBytesIsSkippedWhenAnotherCopyMatches() {
        val wrong = "Apps/phone_cert_162b.bin" to ByteArray(162)
        assertThat(run(zip(wrong, *repository()))).isEqualTo(Libre3ImportResult.Done)
        assertSaved()
    }

    @Test
    fun aWrongFileIsRejectedAndNamed() {
        val entries = prepared().map { if (it.first == "b_table.bin") it.first to ByteArray(40) else it }
        assertThat(run(zip(*entries.toTypedArray()))).isEqualTo(Libre3ImportResult.Mismatch(listOf("b_table.bin")))
        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun missingFilesAreNamedInOrder() {
        val entries = prepared().filterNot { it.first == "b_table.bin" || it.first == "a_table.bin" }
        assertThat(run(zip(*entries.toTypedArray())))
            .isEqualTo(Libre3ImportResult.Missing(listOf("a_table.bin", "b_table.bin")))
    }

    @Test
    fun withoutScalarFileAndWithoutSwiftSourceTheScalarIsMissing() {
        val entries = tables.map { it.key to it.value }.toTypedArray()
        assertThat(run(zip(*entries))).isEqualTo(Libre3ImportResult.Missing(listOf(SCALAR)))
    }

    @Test
    fun aSwiftSourceWithOtherBytesIsAMismatchOfTheScalar() {
        val entries = tables.map { TABLES_DIR + it.key to it.value } + (PHONE_CERT_SWIFT to swiftWith(ByteArray(32)))
        assertThat(run(zip(*entries.toTypedArray()))).isEqualTo(Libre3ImportResult.Mismatch(listOf(SCALAR)))
    }

    @Test
    fun aMismatchIsReportedBeforeMissingFiles() {
        val entries = prepared().filterNot { it.first == "a_table.bin" }
            .map { if (it.first == "b_table.bin") it.first to ByteArray(1) else it }
        assertThat(run(zip(*entries.toTypedArray()))).isEqualTo(Libre3ImportResult.Mismatch(listOf("b_table.bin")))
    }

    @Test
    fun aFileThatIsNotAZipIsRejected() {
        assertThat(run("not a zip at all".toByteArray())).isEqualTo(Libre3ImportResult.NotAZip)
        assertThat(run(ByteArray(0))).isEqualTo(Libre3ImportResult.NotAZip)
        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun aWantedEntryAboveTheLimitIsRefused() {
        assertThat(run(zip(*prepared()), maxEntryBytes = 100)).isEqualTo(Libre3ImportResult.TooLarge)
        assertThat(folder.exists()).isFalse()
    }

    @Test
    fun largeEntriesWithOtherNamesAreIgnored() {
        val big = "LibreCRKit-a86b92f/Docs/big.pdf" to ByteArray(500)
        assertThat(run(zip(big, *prepared()), maxEntryBytes = 400)).isEqualTo(Libre3ImportResult.Done)
        assertSaved()
    }

    @Test
    fun pathsInEntryNamesNeverLeaveTheFolder() {
        val entries = prepared().map { (name, bytes) -> "../../escape/$name" to bytes }
        assertThat(run(zip(*entries.toTypedArray()))).isEqualTo(Libre3ImportResult.Done)
        assertSaved()
        assertThat(File(temp.root, "escape").exists()).isFalse()
        assertThat(File(temp.root.parentFile, "escape").exists()).isFalse()
    }

    @Test
    fun aFailedImportKeepsTheEarlierImport() {
        assertThat(run(zip(*prepared()))).isEqualTo(Libre3ImportResult.Done)
        assertThat(run(zip("a_table.bin" to ByteArray(3)))).isInstanceOf(Libre3ImportResult.Mismatch::class.java)
        assertSaved()
    }

    @Test
    fun aNewImportReplacesTheWholeFolder() {
        folder.mkdirs()
        File(folder, "old_file.bin").writeBytes(ByteArray(5))
        assertThat(run(zip(*prepared()))).isEqualTo(Libre3ImportResult.Done)
        assertSaved()
    }

    @Test
    fun noWorkingFolderIsLeftBehind() {
        run(zip(*prepared()))
        run(zip("a_table.bin" to ByteArray(3)))
        run("junk".toByteArray())
        assertThat(temp.root.list()!!.toList()).containsExactly("keymaterial")
    }
}
