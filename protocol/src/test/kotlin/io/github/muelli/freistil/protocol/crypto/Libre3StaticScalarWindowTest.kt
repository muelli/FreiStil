// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP7d, rule 3). Read-only for the implementing worker.
// The static scalar comes from the key-material source (D1); this test holds none of its bytes.
package io.github.muelli.freistil.protocol.crypto

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class Libre3StaticScalarWindowTest {

    @AfterEach
    fun restoreDefaultSource() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.CLASSPATH
    }

    private fun sourceWith(scalar: ByteArray?) = object : Libre3KeyMaterialSource {
        override fun read(name: String): ByteArray? =
            if (name == Libre3KeyMaterial.STATIC_SCALAR) scalar?.copyOf() else Libre3KeyMaterialSource.CLASSPATH.read(name)
        override fun has(name: String): Boolean = read(name) != null
    }

    @Test
    fun theWindowIsTheKeyMaterialScalarPaddedWithZeros() {
        val scalar = Libre3KeyMaterialSource.CLASSPATH.read(Libre3KeyMaterial.STATIC_SCALAR)!!
        val window = Libre3FirstPairStaticScalarWindow.firstPairIndex1()
        assertThat(window.size).isEqualTo(Libre3FirstPairStaticScalarWindow.WINDOW_SIZE)
        assertThat(window.copyOfRange(0, 32).toList()).isEqualTo(scalar.toList())
        assertThat(window.copyOfRange(32, window.size).all { it == 0.toByte() }).isTrue()
    }

    @Test
    fun theWindowFollowsTheInstalledSource() {
        val other = ByteArray(32) { (it + 1).toByte() }
        Libre3KeyMaterial.source = sourceWith(other)
        assertThat(Libre3FirstPairStaticScalarWindow.firstPairIndex1().copyOfRange(0, 32).toList()).isEqualTo(other.toList())
    }

    @Test
    fun aMissingScalarStopsThePairing() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.NONE
        assertThrows<Libre3CryptoException> { Libre3FirstPairStaticScalarWindow.firstPairIndex1() }
    }

    @Test
    fun aScalarOfTheWrongSizeStopsThePairing() {
        Libre3KeyMaterial.source = sourceWith(ByteArray(31) { 1 })
        assertThrows<Libre3CryptoException> { Libre3FirstPairStaticScalarWindow.firstPairIndex1() }
    }

    @Test
    fun eachCallGivesAFreshCopy() {
        val first = Libre3FirstPairStaticScalarWindow.firstPairIndex1()
        first.fill(0)
        assertThat(Libre3FirstPairStaticScalarWindow.firstPairIndex1().copyOfRange(0, 32).any { it != 0.toByte() }).isTrue()
    }
}
