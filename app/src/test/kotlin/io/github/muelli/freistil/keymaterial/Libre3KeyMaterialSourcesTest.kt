// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10d2a, rule 3). Read-only for the implementing worker.
// The app reads key material from a folder (userImport, filled by the import of WP13) or from its
// assets (bundled, folder keymaterial/ as written by PrepareKeyMaterial). Only file names are read.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3KeyMaterialSourcesTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun aFolderSourceReadsAFileByItsName() {
        val dir = folder.newFolder("keymaterial")
        File(dir, "a.bin").writeBytes(byteArrayOf(1, 2, 3))
        val source = Libre3FileKeyMaterialSource(dir)
        assertThat(source.has("a.bin")).isTrue()
        assertThat(source.read("a.bin")!!.toList()).containsExactly(1.toByte(), 2.toByte(), 3.toByte()).inOrder()
    }

    @Test
    fun aFolderSourceHasNoMissingFile() {
        val source = Libre3FileKeyMaterialSource(folder.newFolder("keymaterial"))
        assertThat(source.has("missing.bin")).isFalse()
        assertThat(source.read("missing.bin")).isNull()
    }

    @Test
    fun aFolderThatDoesNotExistIsEmpty() {
        val source = Libre3FileKeyMaterialSource(File(folder.root, "not-there"))
        assertThat(source.has("a.bin")).isFalse()
        assertThat(source.read("a.bin")).isNull()
    }

    @Test
    fun aFolderSourceReadsNothingOutsideItsFolder() {
        val dir = folder.newFolder("keymaterial")
        File(folder.root, "outside.bin").writeBytes(byteArrayOf(9))
        File(dir, "sub").mkdir()
        File(dir, "sub/inner.bin").writeBytes(byteArrayOf(8))
        val source = Libre3FileKeyMaterialSource(dir)
        for (name in listOf("../outside.bin", "sub/inner.bin", "", ".", "..")) {
            assertThat(source.has(name)).isFalse()
            assertThat(source.read(name)).isNull()
        }
    }

    @Test
    fun aFolderIsNotAFile() {
        val dir = folder.newFolder("keymaterial")
        File(dir, "sub").mkdir()
        assertThat(Libre3FileKeyMaterialSource(dir).has("sub")).isFalse()
    }

    @Test
    fun anAssetSourceHasNoMissingAsset() {
        val source = Libre3AssetKeyMaterialSource(RuntimeEnvironment.getApplication().assets)
        assertThat(source.has("no_such_table.bin")).isFalse()
        assertThat(source.read("no_such_table.bin")).isNull()
    }

    @Test
    fun anAssetSourceReadsNothingOutsideItsFolder() {
        val source = Libre3AssetKeyMaterialSource(RuntimeEnvironment.getApplication().assets)
        assertThat(source.read("../AndroidManifest.xml")).isNull()
        assertThat(source.has("")).isFalse()
    }

    @Test
    fun theUserImportFolderIsInTheAppFiles() {
        val context = RuntimeEnvironment.getApplication()
        assertThat(Libre3KeyMaterialFolders.importFolder(context)).isEqualTo(File(context.filesDir, "keymaterial"))
    }
}
