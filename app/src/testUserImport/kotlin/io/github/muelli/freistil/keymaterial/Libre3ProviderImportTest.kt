// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP22b, rule 3). Read-only for the implementing worker.
// D64: userImport copies from the provider app once, when no material is present and the provider is found.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterialCheck
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3ProviderImportTest {

    private val app get() = RuntimeEnvironment.getApplication()
    // Read on first use. Tests that need it are skipped without the submodule.
    private val real: Map<String, ByteArray> by lazy {
        FakeKeyProvider.realMaterial(Libre3KeyMaterialManifest.load(app.assets).names)
    }

    @Test
    fun theAuthorityIsTheProviderAppAuthority() {
        assertThat(Libre3KeyProviderSource.AUTHORITY).isEqualTo(FakeKeyProvider.AUTHORITY)
    }

    @Test
    fun withoutTheProviderAppNothingIsCopied() {
        assertThat(Libre3KeyProviderSource.isInstalled(app)).isFalse()
        assertThat(Libre3KeyMaterialInstaller.copyFromProvider(app)).isNull()
        assertThat(Libre3KeyMaterialInstaller.state(app)).isEqualTo(Libre3KeyMaterialState.MISSING)
    }

    @Test
    fun theSourceReadsFromTheProvider() {
        FakeKeyProvider.install(real)
        assertThat(Libre3KeyProviderSource.isInstalled(app)).isTrue()
        val name = real.keys.first()
        assertThat(Libre3KeyProviderSource.open(app, name)!!.use { it.readBytes() }).isEqualTo(real.getValue(name))
        assertThat(Libre3KeyProviderSource.open(app, "nothing.bin")).isNull()
    }

    @Test
    fun missingMaterialIsCopiedFromTheProvider() {
        FakeKeyProvider.install(real)
        assertThat(Libre3KeyMaterialInstaller.copyFromProvider(app)).isEqualTo(Libre3ImportResult.Done)
        assertThat(Libre3KeyMaterialInstaller.state(app)).isEqualTo(Libre3KeyMaterialState.IMPORTED)
        real.forEach { (name, bytes) ->
            assertThat(File(Libre3KeyMaterialFolders.importFolder(app), name).readBytes()).isEqualTo(bytes)
        }
    }

    @Test
    fun theCopyServesTheSessionAfterInstall() {
        FakeKeyProvider.install(real)
        Libre3KeyMaterialInstaller.copyFromProvider(app)
        // The new process installs the import folder at start (D35).
        Libre3KeyMaterialInstaller.install(app)
        assertThat(Libre3KeyMaterialCheck.missing()).isEmpty()
    }

    @Test
    fun presentMaterialIsNotCopiedAgain() {
        FakeKeyProvider.install(real)
        assertThat(Libre3KeyMaterialInstaller.copyFromProvider(app)).isEqualTo(Libre3ImportResult.Done)
        val opens = FakeKeyProvider.opens
        assertThat(Libre3KeyMaterialInstaller.copyFromProvider(app)).isNull()
        assertThat(FakeKeyProvider.opens).isEqualTo(opens)
    }

    @Test
    fun aWrongFileFromTheProviderIsRefused() {
        val name = real.keys.first()
        FakeKeyProvider.install(real + (name to ByteArray(real.getValue(name).size)))
        assertThat(Libre3KeyMaterialInstaller.copyFromProvider(app)).isEqualTo(Libre3ImportResult.Mismatch(listOf(name)))
        assertThat(Libre3KeyMaterialInstaller.state(app)).isEqualTo(Libre3KeyMaterialState.MISSING)
    }

    @Test
    fun aProviderWithoutAllFilesGivesMissing() {
        val name = real.keys.sorted().last()
        FakeKeyProvider.install(real - name)
        assertThat(Libre3KeyMaterialInstaller.copyFromProvider(app)).isEqualTo(Libre3ImportResult.Missing(listOf(name)))
        assertThat(Libre3KeyMaterialInstaller.state(app)).isEqualTo(Libre3KeyMaterialState.MISSING)
    }
}
