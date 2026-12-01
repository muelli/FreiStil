// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP5b, rule 3). Read-only for the implementing worker.
// Vectors: LibreCRKit@a86b92f:Tests/LibreCRKitTests/DataPlaneTests.swift lines 516-567.
package io.github.muelli.freistil.protocol.control

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.crypto.Libre3DataPlaneCrypto
import io.github.muelli.freistil.protocol.crypto.Libre3PacketKind
import io.github.muelli.freistil.protocol.parse.Libre3DataFrame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class Libre3PatchControlCommandTest {

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    private fun raw(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test
    fun plaintextsMatchTheReference() {
        assertThat(hex(Libre3PatchControlCommand.historicalBackfillFrom(5).plaintext)).isEqualTo("01000105000000")
        assertThat(hex(Libre3PatchControlCommand.clinicalBackfillFrom(1).plaintext)).isEqualTo("01010101000000")
        assertThat(hex(Libre3PatchControlCommand.historicalBackfillFrom(907).plaintext)).isEqualTo("0100018b030000")
        assertThat(hex(Libre3PatchControlCommand.eventLogFrom(1).plaintext)).isEqualTo("04010000000000")
        assertThat(hex(Libre3PatchControlCommand.factoryData().plaintext)).isEqualTo("06000000000000")
    }

    @Test
    fun theCommandHasNoPublicConstructor() {
        // Rule 9: no caller can build a command from raw bytes. Kotlin adds a synthetic accessor; source cannot call it.
        assertThat(Libre3PatchControlCommand::class.java.constructors.filterNot { it.isSynthetic }).isEmpty()
    }

    @Test
    fun evenTheSyntheticConstructorRefusesTheShutdownCommand() {
        val shutdown = byteArrayOf(0x05, 0, 0, 0, 0, 0, 0)
        val constructors = Libre3PatchControlCommand::class.java.declaredConstructors
        assertThat(constructors).isNotEmpty()
        for (constructor in constructors) {
            constructor.isAccessible = true
            val args = constructor.parameterTypes.map { type ->
                when (type) {
                    String::class.java -> "shutdown"
                    ByteArray::class.java -> shutdown
                    else -> null
                }
            }.toTypedArray()
            val failure = assertThrows<java.lang.reflect.InvocationTargetException> { constructor.newInstance(*args) }
            assertThat(failure.cause).isInstanceOf(IllegalArgumentException::class.java)
        }
    }

    @Test
    fun noFactoryMakesTheShutdownCommand() {
        val all = listOf(
            Libre3PatchControlCommand.historicalBackfillFrom(0),
            Libre3PatchControlCommand.historicalBackfillFrom(65535),
            Libre3PatchControlCommand.clinicalBackfillFrom(0),
            Libre3PatchControlCommand.eventLogFrom(0),
            Libre3PatchControlCommand.eventLogFrom(255),
            Libre3PatchControlCommand.factoryData(),
        )
        for (command in all) {
            assertThat(command.plaintext.size).isEqualTo(Libre3PatchControlCommand.PLAINTEXT_SIZE)
            assertThat(command.plaintext[0]).isNotEqualTo(0x05.toByte())
        }
    }

    @Test
    fun aLifeCountOutsideSixteenBitsIsRefused() {
        assertThrows<IllegalArgumentException> { Libre3PatchControlCommand.historicalBackfillFrom(-1) }
        assertThrows<IllegalArgumentException> { Libre3PatchControlCommand.clinicalBackfillFrom(65536) }
        assertThrows<IllegalArgumentException> { Libre3PatchControlCommand.eventLogFrom(256) }
    }

    @Test
    fun thePlaintextCannotBeChangedFromOutside() {
        val command = Libre3PatchControlCommand.factoryData()
        command.plaintext[0] = 0x05
        assertThat(command.plaintext[0]).isEqualTo(0x06.toByte())
    }

    @Test
    fun aCommandEncryptsToAThirteenByteWriteFrame() {
        val crypto = Libre3DataPlaneCrypto(kEnc = raw("4bbce496a63cc9a435adeeb4f78e1617"), ivEnc = raw("0000000067c72c01"))
        val command = Libre3PatchControlCommand.historicalBackfillFrom(5)
        val frameBytes = command.toWriteFrame(crypto, sequence = 0x0001)
        assertThat(frameBytes.size).isEqualTo(13)
        val frame = Libre3DataFrame.parse(frameBytes)
        assertThat(frame.encrypted.size).isEqualTo(11)
        assertThat(frame.seq).isEqualTo(0x01)
        assertThat(frame.type).isEqualTo(0x00)
        val plain = crypto.decrypt(frame.encrypted, frame.sequenceNumber, Libre3PacketKind.KIND_0)
        assertThat(plain.toList()).isEqualTo(command.plaintext.toList())
    }
}
