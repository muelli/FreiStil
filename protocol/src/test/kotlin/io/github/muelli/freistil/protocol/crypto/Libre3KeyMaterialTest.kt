// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP7b, rule 3). Read-only for the implementing worker.
// The default source reads /keymaterial/<name> from the classpath. The test classpath gets the
// hash-checked material from the keymaterial/ submodule (protocol/build.gradle.kts).
package io.github.muelli.freistil.protocol.crypto

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class Libre3KeyMaterialTest {

    @AfterEach
    fun restoreDefaultSource() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.CLASSPATH
    }

    @Test
    fun theDefaultSourceIsTheClasspath() {
        assertThat(Libre3KeyMaterial.source).isSameInstanceAs(Libre3KeyMaterialSource.CLASSPATH)
    }

    @Test
    fun theClasspathSourceReadsThePhoneCertificate() {
        assertThat(Libre3KeyMaterialSource.CLASSPATH.has(Libre3RuntimeTables.PHONE_CERT)).isTrue()
        assertThat(Libre3KeyMaterialSource.CLASSPATH.read(Libre3RuntimeTables.PHONE_CERT)!!.size).isEqualTo(162)
    }

    @Test
    fun theClasspathSourceReadsTheStaticScalar() {
        assertThat(Libre3KeyMaterialSource.CLASSPATH.read(Libre3KeyMaterial.STATIC_SCALAR)!!.size).isEqualTo(32)
    }

    @Test
    fun aMissingFileIsNullAndNotPresent() {
        assertThat(Libre3KeyMaterialSource.CLASSPATH.read("no_such_table.bin")).isNull()
        assertThat(Libre3KeyMaterialSource.CLASSPATH.has("no_such_table.bin")).isFalse()
    }

    @Test
    fun theTableReaderUsesOnlyTheFileName() {
        val expected = Libre3KeyMaterialSource.CLASSPATH.read(Libre3RuntimeTables.PHONE_CERT)!!
        assertThat(libre3ReadTable("/libre3/${Libre3RuntimeTables.PHONE_CERT}")!!.toList()).isEqualTo(expected.toList())
        assertThat(libre3HasTable("/libre3/${Libre3RuntimeTables.PHONE_CERT}")).isTrue()
    }

    @Test
    fun anInstalledSourceReplacesTheClasspath() {
        val files = mapOf("a.bin" to byteArrayOf(1, 2, 3))
        Libre3KeyMaterial.source = object : Libre3KeyMaterialSource {
            override fun read(name: String): ByteArray? = files[name]?.copyOf()
            override fun has(name: String): Boolean = name in files
        }
        assertThat(libre3ReadTable("/libre3/a.bin")!!.toList()).containsExactly(1.toByte(), 2.toByte(), 3.toByte()).inOrder()
        assertThat(libre3HasTable("/libre3/a.bin")).isTrue()
        assertThat(libre3ReadTable("/libre3/${Libre3RuntimeTables.PHONE_CERT}")).isNull()
    }

    @Test
    fun theNoneSourceHasNothing() {
        Libre3KeyMaterial.source = Libre3KeyMaterialSource.NONE
        assertThat(libre3ReadTable("/libre3/${Libre3RuntimeTables.PHONE_CERT}")).isNull()
        assertThat(libre3HasTable("/libre3/${Libre3RuntimeTables.PHONE_CERT}")).isFalse()
        assertThat(Libre3RuntimeTables.pairingTablesPresent()).isFalse()
    }
}
