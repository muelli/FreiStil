// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13a, rule 3). Read-only for the implementing worker.
// Both flavours carry the hash manifest (hashes only, no key material) as assets under
// keymaterial-manifest/. It must be the same as keymaterial-manifest/ in the repository root.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3KeyMaterialManifestTest {

    private val root = File(System.getProperty("user.dir")!!).resolve("../keymaterial-manifest")

    @Test
    fun parseReadsHashAndNamePerLineAndSkipsBlankLines() {
        val manifest = Libre3KeyMaterialManifest.parse(
            "aa11  first.bin\n\nbb22  second_file.bin\n",
            "cc33  static scalar from PhoneCert.swift\n",
        )
        assertThat(manifest.tables).containsExactly("first.bin", "aa11", "second_file.bin", "bb22")
        assertThat(manifest.scalarSha256).isEqualTo("cc33")
        assertThat(manifest.names).containsExactly("first.bin", "second_file.bin", "static_scalar.bin")
    }

    @Test
    fun aScalarFileWithOnlyTheHashIsRead() {
        assertThat(Libre3KeyMaterialManifest.parse("", "dd44\n").scalarSha256).isEqualTo("dd44")
    }

    @Test
    fun theAppCarriesTheManifestOfTheRepository() {
        val loaded = Libre3KeyMaterialManifest.load(RuntimeEnvironment.getApplication().assets)
        val expected = Libre3KeyMaterialManifest.parse(
            root.resolve("SHA256SUMS").readText(),
            root.resolve("STATIC_SCALAR.sha256").readText(),
        )
        assertThat(loaded.tables).isEqualTo(expected.tables)
        assertThat(loaded.scalarSha256).isEqualTo(expected.scalarSha256)
        assertThat(loaded.tables).hasSize(36)
        assertThat(loaded.names).hasSize(37)
    }

    @Test
    fun theManifestAssetsHoldTheTwoHashFilesOnly() {
        val assets = RuntimeEnvironment.getApplication().assets
        assertThat(assets.list("keymaterial-manifest").orEmpty().toList())
            .containsExactly("SHA256SUMS", "STATIC_SCALAR.sha256")
    }
}
