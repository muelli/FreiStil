// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10d2a, rule 3). Read-only for the implementing worker.
// The bundled flavour installs its assets as the key-material source at app start (D35).
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterial
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterialCheck
import io.github.muelli.freistil.protocol.crypto.Libre3RuntimeTables
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3BundledKeyMaterialTest {

    @Test
    fun theAppStartInstallsTheAssetSource() {
        RuntimeEnvironment.getApplication()
        assertThat(Libre3KeyMaterial.source).isInstanceOf(Libre3AssetKeyMaterialSource::class.java)
    }

    @Test
    fun theAssetsHoldThePhoneCertificate() {
        val source = Libre3AssetKeyMaterialSource(RuntimeEnvironment.getApplication().assets)
        assertThat(source.read(Libre3RuntimeTables.PHONE_CERT)!!.size).isEqualTo(162)
        assertThat(source.read(Libre3KeyMaterial.STATIC_SCALAR)!!.size).isEqualTo(32)
    }

    @Test
    fun nothingIsMissingInTheBundledFlavour() {
        RuntimeEnvironment.getApplication()
        assertThat(Libre3KeyMaterialCheck.missing()).isEmpty()
    }
}
