// SPDX-License-Identifier: AGPL-3.0-or-later
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register
import java.security.MessageDigest

/**
 * Copies the key material for the bundled flavour out of the keymaterial/ submodule, after checking
 * every byte against keymaterial-manifest/. Fails with a clear message when the submodule is absent.
 * Output: assets/keymaterial/<36 table files> and assets/keymaterial/static_scalar.bin (32 bytes).
 */
abstract class PrepareKeyMaterial : DefaultTask() {
    @get:Internal
    abstract val submoduleDir: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val submoduleFiles: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val tableManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val scalarManifest: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @TaskAction
    fun prepare() {
        val root = submoduleDir.get().asFile
        val tables = root.resolve("Sources/LibreCRKit/Resources/RuntimeTables")
        val phoneCertSwift = root.resolve("Sources/LibreCRKit/Pairing/PhoneCert.swift")
        if (!tables.isDirectory || !phoneCertSwift.isFile) {
            throw GradleException(
                "The bundled flavour needs the key-material submodule at keymaterial/, which is missing.\n" +
                    "Run: git submodule update --init keymaterial\n" +
                    "The default flavour (userImport) needs no submodule: ./gradlew assembleUserImportRelease"
            )
        }
        val out = outputDir.get().asFile.resolve("keymaterial")
        out.deleteRecursively()
        out.mkdirs()

        val problems = mutableListOf<String>()
        tableManifest.get().asFile.readLines().filter { it.isNotBlank() }.forEach { line ->
            val (expected, name) = line.trim().split(Regex("\\s+"), limit = 2)
            val file = tables.resolve(name)
            if (!file.isFile) {
                problems += "missing: $name"
                return@forEach
            }
            val bytes = file.readBytes()
            if (sha256(bytes) != expected) problems += "hash mismatch: $name" else out.resolve(name).writeBytes(bytes)
        }

        // The scalar is a Swift array literal, not a file: LibreCRKit@a86b92f PhoneCert.swift:95-100.
        val literal = Regex("""firstPairIndex1Prefix: \[UInt8] = \[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
            .find(phoneCertSwift.readText())?.groupValues?.get(1)
        val scalar = literal?.let { body ->
            Regex("0x([0-9a-fA-F]{2})").findAll(body).map { it.groupValues[1].toInt(16).toByte() }.toList().toByteArray()
        }
        val expectedScalar = scalarManifest.get().asFile.readText().trim().split(Regex("\\s+"))[0]
        when {
            scalar == null -> problems += "static scalar: array firstPairIndex1Prefix not found in PhoneCert.swift"
            scalar.size != 32 -> problems += "static scalar: expected 32 bytes, found ${scalar.size}"
            sha256(scalar) != expectedScalar -> problems += "static scalar: hash mismatch"
            else -> out.resolve("static_scalar.bin").writeBytes(scalar)
        }

        if (problems.isNotEmpty()) {
            out.deleteRecursively()
            throw GradleException(
                "Key material in keymaterial/ does not match keymaterial-manifest/ " +
                    "(submodule moved off its pin?):\n  " + problems.joinToString("\n  ")
            )
        }
    }
}

/**
 * Registers [PrepareKeyMaterial] with the submodule and manifest paths of this repository.
 * Output: <build>/generated/keymaterial/keymaterial/ (36 tables and static_scalar.bin).
 */
fun Project.registerPrepareKeyMaterial(name: String): TaskProvider<PrepareKeyMaterial> =
    tasks.register<PrepareKeyMaterial>(name) {
        val root = rootProject.layout.projectDirectory
        val sub = root.dir("keymaterial")
        submoduleDir.set(sub)
        submoduleFiles.from(sub.dir("Sources/LibreCRKit/Resources/RuntimeTables"), sub.file("Sources/LibreCRKit/Pairing/PhoneCert.swift"))
        tableManifest.set(root.file("keymaterial-manifest/SHA256SUMS"))
        scalarManifest.set(root.file("keymaterial-manifest/STATIC_SCALAR.sha256"))
        outputDir.set(layout.buildDirectory.dir("generated/keymaterial"))
    }
