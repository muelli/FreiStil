// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP8, rule 3). Read-only for the implementing worker.
// Tag answers: LibreCRKit@a86b92f captured frames, as used by the ported Libre3NfcSessionTest
// (protocol/src/test/.../nfc/Libre3NfcSessionTest.kt lines 21-29). Error answer 00 A5 01 B1:
// LibreCRDroid@30b9091:protocol/src/test/kotlin/re/abbot/librecr/protocol/NfcActivationModelsTest.kt:22-26 (WP8b, D47).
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
import io.github.muelli.freistil.protocol.nfc.Libre3NfcUids
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class Libre3NfcScanGateTest {

    private companion object {
        const val RUNNING_SENSOR = "00a50001000200010060541e020401040c04305252433938394151c6ca"
        const val TAKEOVER_ANSWER = "00a50058f9b8df22cc02bafbbbfc2bee698e6e"
        const val NOW_MS = 1_777_216_509_000L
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

    @Test
    fun aRunningSensorIsTakenOverAndStored() {
        val outcome = gate.handle(FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER))
        assertThat(outcome).isInstanceOf(Libre3NfcScanOutcome.Stored::class.java)
        assertThat((outcome as Libre3NfcScanOutcome.Stored).result.commandUsed).isEqualTo(Libre3NfcUids.CMD_SWITCH_RECEIVER)
        assertThat(store.saveCount).isEqualTo(1)
    }

    @Test
    fun afterOneStoredScanFurtherTagsAreIgnoredUntilReset() {
        gate.handle(FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER))
        val second = FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER)
        assertThat(gate.handle(second)).isEqualTo(Libre3NfcScanOutcome.Ignored)
        assertThat(second.calls).isEqualTo(0)
        gate.reset()
        assertThat(gate.handle(second)).isInstanceOf(Libre3NfcScanOutcome.Stored::class.java)
        assertThat(store.saveCount).isEqualTo(2)
    }

    @Test
    fun anErrorAnswerReportsItsCodeAndTheGateOpensAgain() {
        val outcome = gate.handle(FakeTag(RUNNING_SENSOR, "00a501b1"))
        assertThat(outcome).isEqualTo(Libre3NfcScanOutcome.Failed(Libre3NfcFailure.SENSOR_REFUSED, sensorCode = 0xB1))
        assertThat(store.saveCount).isEqualTo(0)
        assertThat(gate.handle(FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER))).isInstanceOf(Libre3NfcScanOutcome.Stored::class.java)
    }

    // WP14 log of 2026-12-04: the code reached the screen but not the log.
    @Test
    fun theLogLineOfAnErrorAnswerCarriesTheCode() {
        val lines = mutableListOf<String>()
        val oldSink = Libre3Log.sink
        Libre3Log.sink = Libre3LogSink { _, message, _ -> lines.add(message) }
        try {
            gate.handle(FakeTag(RUNNING_SENSOR, "00a501b1"))
        } finally {
            Libre3Log.sink = oldSink
        }
        val line = lines.single { "NFC scan failed" in it }
        assertThat(line).contains("sensor code 0xB1")
        assertThat(line).endsWith("answer starts 00a501")
    }

    @Test
    fun aRefusalByTheAnswerFlagHasNoSensorCode() {
        val outcome = gate.handle(FakeTag(RUNNING_SENSOR, "010f"))
        assertThat(outcome).isEqualTo(Libre3NfcScanOutcome.Failed(Libre3NfcFailure.SENSOR_REFUSED, sensorCode = null))
    }

    @Test
    fun aTagThatIsNotNfcVIsNotALibre3Sensor() {
        assertThat(gate.handle(null)).isEqualTo(Libre3NfcScanOutcome.Failed(Libre3NfcFailure.NOT_A_LIBRE3_SENSOR, sensorCode = null))
        assertThat(gate.handle(FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER))).isInstanceOf(Libre3NfcScanOutcome.Stored::class.java)
    }

    @Test
    fun aBrokenLinkIsLinkLost() {
        val broken = Libre3NfcTransceiver { throw java.io.IOException("tag lost") }
        assertThat(gate.handle(broken)).isEqualTo(Libre3NfcScanOutcome.Failed(Libre3NfcFailure.LINK_LOST, sensorCode = null))
    }

    @Test
    fun aSecondTagWhileOneIsBeingReadIsIgnored() {
        val inside = CountDownLatch(1)
        val release = CountDownLatch(1)
        val slow = object : Libre3NfcTransceiver {
            val delegate = FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER)
            override fun transceive(frame: ByteArray): ByteArray {
                inside.countDown()
                release.await(5, TimeUnit.SECONDS)
                return delegate.transceive(frame)
            }
        }
        var first: Libre3NfcScanOutcome? = null
        val worker = thread { first = gate.handle(slow) }
        assertThat(inside.await(5, TimeUnit.SECONDS)).isTrue()
        val other = FakeTag(RUNNING_SENSOR, TAKEOVER_ANSWER)
        assertThat(gate.handle(other)).isEqualTo(Libre3NfcScanOutcome.Ignored)
        assertThat(other.calls).isEqualTo(0)
        release.countDown()
        worker.join(5000)
        assertThat(first).isInstanceOf(Libre3NfcScanOutcome.Stored::class.java)
        assertThat(store.saveCount).isEqualTo(1)
    }
}
