// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10d2a, rule 3). Read-only for the implementing worker.
// The userImport flavour ships no key material and reads only the import folder (D35, WP13).
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterial
import io.github.muelli.freistil.protocol.crypto.Libre3RuntimeTables
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3UserImportKeyMaterialTest {

    @Test
    fun theAppStartInstallsTheImportFolderSource() {
        RuntimeEnvironment.getApplication()
        assertThat(Libre3KeyMaterial.source).isInstanceOf(Libre3FileKeyMaterialSource::class.java)
    }

    @Test
    fun theApkCarriesNoKeyMaterial() {
        val assets = RuntimeEnvironment.getApplication().assets
        assertThat(assets.list("keymaterial").orEmpty().toList()).isEmpty()
        assertThat(Libre3AssetKeyMaterialSource(assets).has(Libre3RuntimeTables.PHONE_CERT)).isFalse()
    }

    @Test
    fun withoutAnImportTheSourceHasNoPhoneCertificate() {
        RuntimeEnvironment.getApplication()
        assertThat(Libre3KeyMaterial.source.has(Libre3RuntimeTables.PHONE_CERT)).isFalse()
    }
}
