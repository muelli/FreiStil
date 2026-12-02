// SPDX-License-Identifier: AGPL-3.0-or-later
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

/**
 * Copies the two hash files of keymaterial-manifest/ into the assets. Hashes only, no key material.
 * Output: assets/keymaterial-manifest/SHA256SUMS and assets/keymaterial-manifest/STATIC_SCALAR.sha256.
 */
abstract class ManifestAssets : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val manifestFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copyManifest() {
        val out = outputDir.get().asFile.resolve("keymaterial-manifest")
        out.deleteRecursively()
        out.mkdirs()
        manifestFiles.files.forEach { it.copyTo(out.resolve(it.name)) }
    }
}

/**
 * Registers [ManifestAssets] with the manifest files of this repository.
 * Output: <build>/generated/keymaterial-manifest/keymaterial-manifest/ (two files).
 */
fun Project.registerManifestAssets(name: String): TaskProvider<ManifestAssets> =
    tasks.register<ManifestAssets>(name) {
        val root = rootProject.layout.projectDirectory
        manifestFiles.from(
            root.file("keymaterial-manifest/SHA256SUMS"),
            root.file("keymaterial-manifest/STATIC_SCALAR.sha256"),
        )
        outputDir.set(layout.buildDirectory.dir("generated/keymaterial-manifest"))
    }
