// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.keymaterial

import android.content.res.AssetManager
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterial
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** Expected SHA-256 hashes of the key material. Hashes only, no key material. */
class Libre3KeyMaterialManifest(val tables: Map<String, String>, val scalarSha256: String) {

    /** Table names plus Libre3KeyMaterial.STATIC_SCALAR ("static_scalar.bin"). */
    val names: Set<String> = tables.keys + Libre3KeyMaterial.STATIC_SCALAR

    companion object {
        /** Each line is "<sha256hex>  <name>". The scalar file has the hash as first token. */
        fun parse(sha256sums: String, scalarSha256File: String): Libre3KeyMaterialManifest {
            val tables = sha256sums.lineSequence()
                .filter { it.isNotBlank() }
                .associate { line ->
                    val (hash, name) = line.trim().split(Regex("\\s+"), limit = 2)
                    name to hash
                }
            val scalar = scalarSha256File.trim().split(Regex("\\s+"))[0]
            return Libre3KeyMaterialManifest(tables, scalar)
        }

        /** Reads keymaterial-manifest/SHA256SUMS and keymaterial-manifest/STATIC_SCALAR.sha256 from the assets. */
        fun load(assets: AssetManager): Libre3KeyMaterialManifest {
            val sums = assets.open("keymaterial-manifest/SHA256SUMS").bufferedReader().use { it.readText() }
            val scalar = assets.open("keymaterial-manifest/STATIC_SCALAR.sha256").bufferedReader().use { it.readText() }
            return parse(sums, scalar)
        }
    }
}

sealed interface Libre3ImportResult {
    data object Done : Libre3ImportResult
    data object NotAZip : Libre3ImportResult
    data object TooLarge : Libre3ImportResult
    data class Missing(val names: List<String>) : Libre3ImportResult
    data class Mismatch(val names: List<String>) : Libre3ImportResult
}

/** A name for the log. R8 renames the classes in a release build, so the class name is not usable. */
fun Libre3ImportResult.logName(): String = when (this) {
    Libre3ImportResult.Done -> "Done"
    Libre3ImportResult.NotAZip -> "NotAZip"
    Libre3ImportResult.TooLarge -> "TooLarge"
    is Libre3ImportResult.Missing -> "Missing(${names.size})"
    is Libre3ImportResult.Mismatch -> "Mismatch(${names.size})"
}

/** Imports the key material from one ZIP. Saves the folder only when every file matches. */
class Libre3KeyMaterialImporter(
    private val manifest: Libre3KeyMaterialManifest,
    private val folder: File,
    private val maxEntryBytes: Long = 4L * 1024 * 1024,
) {
    private val wanted = manifest.names + PHONE_CERT_SWIFT

    fun import(input: InputStream): Libre3ImportResult {
        // Working folders left over from an earlier run are not needed. Remove them.
        stagingFolder().deleteRecursively()
        previousFolder().deleteRecursively()
        return try {
            decide(scan(input))
        } catch (refused: Refused) {
            refused.result
        }
    }

    /**
     * Imports the key material file by file, for example from the provider app (D64).
     * [open] gives the stream for one manifest name, or null when the file is absent.
     * The same checks and the same save as [import]. Closes every stream it gets.
     */
    fun importFiles(open: (String) -> InputStream?): Libre3ImportResult {
        stagingFolder().deleteRecursively()
        previousFolder().deleteRecursively()
        val scan = Scan()
        for (name in manifest.names) {
            // A file that cannot be opened or read counts as not seen.
            val stream = try {
                open(name)
            } catch (e: IOException) {
                null
            } ?: continue
            val bytes = try {
                stream.use { readBounded(it) }
            } catch (e: IOException) {
                continue
            } ?: return Libre3ImportResult.TooLarge
            checkFile(name, bytes, scan)
        }
        return decide(scan)
    }

    // A wrong file is reported first. It tells the user more than a missing one.
    private fun decide(scan: Scan): Libre3ImportResult {
        val mismatch = manifest.names.filter { it in scan.seen && it !in scan.matched }
        val missing = manifest.names.filter { it !in scan.seen }
        return when {
            mismatch.isNotEmpty() -> Libre3ImportResult.Mismatch(mismatch.sorted())
            missing.isNotEmpty() -> Libre3ImportResult.Missing(missing.sorted())
            else -> {
                save(scan.matched)
                Libre3ImportResult.Done
            }
        }
    }

    private class Refused(val result: Libre3ImportResult) : Exception()

    private class Scan {
        val matched = mutableMapOf<String, ByteArray>()
        val seen = mutableSetOf<String>()
    }

    private fun scan(input: InputStream): Scan {
        val result = Scan()
        try {
            val zip = ZipInputStream(input)
            var entries = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entry.isDirectory) continue
                val name = baseName(entry.name)
                if (name !in wanted) continue
                val bytes = readBounded(zip) ?: throw Refused(Libre3ImportResult.TooLarge)
                if (name == PHONE_CERT_SWIFT) checkSwift(bytes, result) else checkFile(name, bytes, result)
            }
            if (entries == 0) throw Refused(Libre3ImportResult.NotAZip)
        } catch (e: ZipException) {
            throw Refused(Libre3ImportResult.NotAZip)
        }
        return result
    }

    // Entry paths never reach the file system. Only the base name counts.
    private fun baseName(entryName: String): String =
        entryName.substringAfterLast('/').substringAfterLast('\\')

    // Reads at most maxEntryBytes. The size in the entry header is not trusted.
    private fun readBounded(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > maxEntryBytes) return null
            out.write(buffer, 0, n)
        }
    }

    private fun checkFile(name: String, bytes: ByteArray, result: Scan) {
        result.seen += name
        val expected = if (name == Libre3KeyMaterial.STATIC_SCALAR) {
            manifest.scalarSha256
        } else {
            manifest.tables.getValue(name)
        }
        keep(name, bytes, expected, result)
    }

    // Ported from buildSrc/src/main/kotlin/PrepareKeyMaterial.kt, which cites LibreCRKit@a86b92f PhoneCert.swift:95-100
    private fun checkSwift(swift: ByteArray, result: Scan) {
        val body = PREFIX.find(String(swift, Charsets.UTF_8))?.groupValues?.get(1) ?: return
        result.seen += Libre3KeyMaterial.STATIC_SCALAR
        val scalar = HEX_BYTE.findAll(body).map { it.groupValues[1].toInt(16).toByte() }.toList().toByteArray()
        if (scalar.size == 32) keep(Libre3KeyMaterial.STATIC_SCALAR, scalar, manifest.scalarSha256, result)
    }

    // The first copy with the expected hash wins. Other copies are ignored.
    private fun keep(name: String, bytes: ByteArray, expected: String, result: Scan) {
        if (name !in result.matched && sha256(bytes).equals(expected, ignoreCase = true)) {
            result.matched[name] = bytes
        }
    }

    // Writes to a sibling folder first. The old folder survives a failed write or move.
    private fun save(matched: Map<String, ByteArray>) {
        val staging = stagingFolder()
        val previous = previousFolder()
        try {
            staging.mkdirs()
            matched.forEach { (name, bytes) -> File(staging, name).writeBytes(bytes) }
            if (folder.exists() && !folder.renameTo(previous)) throw IOException("Cannot move the old key material.")
            if (!staging.renameTo(folder)) {
                // Put the old import back. The user keeps a working state.
                previous.renameTo(folder)
                throw IOException("Cannot move the key material into place.")
            }
        } finally {
            staging.deleteRecursively()
            previous.deleteRecursively()
        }
    }

    private fun stagingFolder(): File = File(folder.parentFile, folder.name + ".new")

    private fun previousFolder(): File = File(folder.parentFile, folder.name + ".old")

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private companion object {
        const val PHONE_CERT_SWIFT = "PhoneCert.swift"
        val PREFIX = Regex("""firstPairIndex1Prefix: \[UInt8] = \[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
        val HEX_BYTE = Regex("0x([0-9a-fA-F]{2})")
    }
}
