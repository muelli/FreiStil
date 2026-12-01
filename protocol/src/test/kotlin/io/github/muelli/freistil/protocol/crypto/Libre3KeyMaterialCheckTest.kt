// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP7 acceptance, rule 3). Read-only for the worker.
// Plan WP7: "clear material missing state without it". The session refuses a first pairing with
// FIRST_PAIR_NOT_AVAILABLE when the app passes firstPairAvailable = false.
package io.github.muelli.freistil.protocol.crypto

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.session.Libre3SessionStartPolicy
import io.github.muelli.freistil.protocol.session.Libre3StartRefusal
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.io.File

class Libre3KeyMaterialCheckTest {

    @AfterEach
    fun restoreDefaultSource() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.CLASSPATH
    }

    private fun classpathWithout(vararg names: String, change: (String, ByteArray) -> ByteArray = { _, b -> b }) =
        object : Libre3KeyMaterialSource {
            override fun read(name: String): ByteArray? =
                if (name in names) null else Libre3KeyMaterialSource.CLASSPATH.read(name)?.let { change(name, it) }
            override fun has(name: String): Boolean = name !in names && Libre3KeyMaterialSource.CLASSPATH.has(name)
        }

    /** The 36 table names of keymaterial-manifest/SHA256SUMS, plus the static scalar. */
    private fun manifestNames(): Set<String> =
        File("../keymaterial-manifest/SHA256SUMS").readLines().filter { it.isNotBlank() }
            .map { it.trim().split(Regex("\\s+"))[1] }.toSet() + Libre3KeyMaterial.STATIC_SCALAR

    @Test
    fun withTheMaterialPresentAFirstPairingIsAvailable() {
        assertThat(Libre3KeyMaterialCheck.missing()).isEmpty()
        assertThat(Libre3KeyMaterialCheck.firstPairAvailable()).isTrue()
    }

    @Test
    fun withoutMaterialEveryManifestFileIsNamedAsMissing() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.NONE
        assertThat(Libre3KeyMaterialCheck.missing().toSet()).isEqualTo(manifestNames())
        assertThat(Libre3KeyMaterialCheck.firstPairAvailable()).isFalse()
    }

    @Test
    fun aMissingStaticScalarAloneIsReported() {
        Libre3KeyMaterial.source = classpathWithout(Libre3KeyMaterial.STATIC_SCALAR)
        assertThat(Libre3KeyMaterialCheck.missing()).containsExactly(Libre3KeyMaterial.STATIC_SCALAR)
        assertThat(Libre3KeyMaterialCheck.firstPairAvailable()).isFalse()
    }

    @Test
    fun anUnusablePhoneCertificateMakesFirstPairingUnavailable() {
        Libre3KeyMaterial.source = classpathWithout(change = { name, bytes ->
            if (name == Libre3RuntimeTables.PHONE_CERT) bytes.copyOf().also { it[1] = 0x00 } else bytes
        })
        assertThat(Libre3KeyMaterialCheck.firstPairAvailable()).isFalse()
    }

    @Test
    fun theSessionRefusesAFirstPairingWithoutMaterial() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.NONE
        val decision = Libre3SessionStartPolicy.decide(
            hasStoredSensor = true,
            pinWriteFinished = true,
            hasPairingKey = false,
            firstPairAvailable = Libre3KeyMaterialCheck.firstPairAvailable(),
        )
        assertThat(decision.refusal).isEqualTo(Libre3StartRefusal.FIRST_PAIR_NOT_AVAILABLE)
    }

    @Test
    fun aReconnectNeedsNoMaterial() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.NONE
        val decision = Libre3SessionStartPolicy.decide(
            hasStoredSensor = true,
            pinWriteFinished = true,
            hasPairingKey = true,
            firstPairAvailable = Libre3KeyMaterialCheck.firstPairAvailable(),
        )
        assertThat(decision.refusal).isNull()
    }
}
