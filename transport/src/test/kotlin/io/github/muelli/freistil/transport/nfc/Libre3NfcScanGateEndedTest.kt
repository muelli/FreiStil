// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP31, rule 3). Read-only for the implementing worker.
// D83: an ended sensor gets no A0 or A8, and the gate reports it as ended.
// Sensor states: DiaBLE@e6a909c:DiaBLE/Libre3.swift:17-39 (5 expired, 6 terminated, 7 error, 8 terminated after an error).
// Codes: DiaBLE@e6a909c:DiaBLE/Libre3.swift:1099-1100 (A8 gives error 0x1B0 on an expired sensor), :1110 (0xb0 / 0xb2).
// Patch info: the captured frame of Libre3NfcScanGateTest, state byte (index 17) changed. The parser has no CRC check.
package io.github.muelli.freistil.transport.nfc

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.Libre3LogSink
import io.github.muelli.freistil.protocol.identity.Libre3IdentityStore
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.nfc.Libre3NfcException
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import io.github.muelli.freistil.protocol.nfc.Libre3NfcSession
import io.github.muelli.freistil.protocol.nfc.Libre3NfcTransceiver
import org.junit.Test

class Libre3NfcScanGateEndedTest {

    private companion object {
        const val RUNNING_SENSOR = "00a50001000200010060541e020401040c04305252433938394151c6ca"
        const val TAKEOVER_ANSWER = "00a50058f9b8df22cc02bafbbbfc2bee698e6e"
        const val NOW_MS = 1_777_216_509_000L

        /** The captured patch info with another state byte. */
        fun withState(state: Int): String =
            RUNNING_SENSOR.substring(0, 34) + "%02x".format(state) + RUNNING_SENSOR.substring(36)
    }

    private class FakeStore : Libre3IdentityStore {
        var saveCount = 0
        override fun receiverId(): Int = 0x6F0D8378
        override fun saveIdentityAndWait(identity: Libre3SensorIdentity): Boolean {
            saveCount++
            return true
        }
    }

    private class FakeTag(private vararg val answers: String) : Libre3NfcTransceiver {
        var calls = 0
        override fun transceive(frame: ByteArray): ByteArray {
            if (calls >= answers.size) throw Libre3NfcException("no answer left")
            return answers[calls++].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        }
    }

    private val store = FakeStore()
    private val gate = Libre3NfcScanGate(Libre3NfcSession(store, nowMs = { NOW_MS }))

    private val ended = Libre3NfcScanOutcome.Failed(Libre3NfcFailure.SENSOR_REFUSED, sensorCode = null, sensorEnded = true)

    @Test
    fun theTestFrameReallyHoldsTheStateAtIndex17() {
        assertThat(withState(0x04)).isEqualTo(RUNNING_SENSOR)
    }

    @Test
    fun anExpiredSensorGetsNoActivationCommand() {
        val tag = FakeTag(withState(0x05), TAKEOVER_ANSWER)
        assertThat(gate.handle(tag)).isEqualTo(ended)
        assertThat(tag.calls).isEqualTo(1)
        assertThat(store.saveCount).isEqualTo(0)
    }

    @Test
    fun aTerminatedSensorGetsNoActivationCommand() {
        val tag = FakeTag(withState(0x06), TAKEOVER_ANSWER)
        assertThat(gate.handle(tag)).isEqualTo(ended)
        assertThat(tag.calls).isEqualTo(1)
    }

    // The user's sensor of 2026-12-05.
    @Test
    fun aSensorTerminatedAfterAnErrorGetsNoActivationCommand() {
        val tag = FakeTag(withState(0x08), TAKEOVER_ANSWER)
        assertThat(gate.handle(tag)).isEqualTo(ended)
        assertThat(tag.calls).isEqualTo(1)
    }

    // The user's sensor answered B1 in state 7, so state 7 still gets A8.
    @Test
    fun aSensorInTheErrorStateStillGetsA8() {
        val tag = FakeTag(withState(0x07), TAKEOVER_ANSWER)
        assertThat(gate.handle(tag)).isInstanceOf(Libre3NfcScanOutcome.Stored::class.java)
        assertThat(tag.calls).isEqualTo(2)
    }

    @Test
    fun theGateOpensAgainAfterAnEndedSensor() {
        gate.handle(FakeTag(withState(0x08)))
        assertThat(gate.handle(FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER))).isInstanceOf(Libre3NfcScanOutcome.Stored::class.java)
    }

    @Test
    fun theLogLineNamesTheEndedState() {
        val lines = mutableListOf<String>()
        val oldSink = Libre3Log.sink
        Libre3Log.sink = Libre3LogSink { _, message, _ -> lines.add(message) }
        try {
            gate.handle(FakeTag(withState(0x08)))
        } finally {
            Libre3Log.sink = oldSink
        }
        val line = lines.single { "NFC scan failed" in it }
        assertThat(line).contains("sensor has ended")
        assertThat(line).contains("state=0x08")
    }

    @Test
    fun codeB0MeansEnded() {
        assertThat(gate.handle(FakeTag(RUNNING_SENSOR, "00a501b0")))
            .isEqualTo(Libre3NfcScanOutcome.Failed(Libre3NfcFailure.SENSOR_REFUSED, sensorCode = 0xB0, sensorEnded = true))
    }

    @Test
    fun codeB2MeansEnded() {
        assertThat(gate.handle(FakeTag(RUNNING_SENSOR, "00a501b2")))
            .isEqualTo(Libre3NfcScanOutcome.Failed(Libre3NfcFailure.SENSOR_REFUSED, sensorCode = 0xB2, sensorEnded = true))
    }

    @Test
    fun codeB1IsNotEnded() {
        assertThat(gate.handle(FakeTag(RUNNING_SENSOR, "00a501b1")))
            .isEqualTo(Libre3NfcScanOutcome.Failed(Libre3NfcFailure.SENSOR_REFUSED, sensorCode = 0xB1, sensorEnded = false))
    }
}
