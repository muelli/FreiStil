// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP22b, rule 3). Read-only for the implementing worker.
// D64: the bundled flavour has fixed material and never reads the provider app.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3BundledProviderTest {

    @Test
    fun theBundledFlavourNeverCopies() {
        val app = RuntimeEnvironment.getApplication()
        FakeKeyProvider.install(mapOf("a.bin" to ByteArray(1)))
        assertThat(Libre3KeyMaterialInstaller.copyFromProvider(app)).isNull()
        assertThat(FakeKeyProvider.opens).isEqualTo(0)
    }
}
