// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13a, rule 3). Read-only for the implementing worker.
// With the real material from the keymaterial/ submodule: a ZIP of the LibreCRKit tree and a ZIP of
// the prepared files both import, and give the same bytes as the bundled build.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3BundledImportTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val assets = RuntimeEnvironment.getApplication().assets
    private val manifest = Libre3KeyMaterialManifest.load(assets)
    private val tree = File(System.getProperty("user.dir")!!).resolve("../keymaterial")

    private fun zipOf(entries: List<Pair<String, ByteArray>>): ByteArray {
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

    private fun bundled(name: String) = assets.open("keymaterial/$name").use { it.readBytes() }

    private fun assertSameAsBundled(folder: File) {
        assertThat(folder.list()!!.toSet()).isEqualTo(manifest.names)
        manifest.names.forEach { assertThat(File(folder, it).readBytes()).isEqualTo(bundled(it)) }
    }

    @Test
    fun aZipOfTheLibreCrKitTreeImports() {
        val entries = tree.walkTopDown()
            .filter { it.isFile && !it.path.contains("/.git/") }
            .map { "LibreCRKit-a86b92f/" + it.relativeTo(tree).path to it.readBytes() }
            .toList()
        val folder = File(temp.root, "keymaterial")
        val result = Libre3KeyMaterialImporter(manifest, folder).import(ByteArrayInputStream(zipOf(entries)))
        assertThat(result).isEqualTo(Libre3ImportResult.Done)
        assertSameAsBundled(folder)
    }

    @Test
    fun aZipOfThePreparedFilesImports() {
        val entries = manifest.names.map { it to bundled(it) }
        val folder = File(temp.root, "keymaterial")
        val result = Libre3KeyMaterialImporter(manifest, folder).import(ByteArrayInputStream(zipOf(entries)))
        assertThat(result).isEqualTo(Libre3ImportResult.Done)
        assertSameAsBundled(folder)
    }
}
