// SPDX-License-Identifier: AGPL-3.0-or-later
// Single-flight logic of AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/androidMain/kotlin/app/aaps/plugins/libre3/nfc/Libre3NfcReader.kt (handleTag), without Android types.
package io.github.muelli.freistil.transport.nfc

import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.Libre3LogMarkers
import io.github.muelli.freistil.protocol.nfc.Libre3NfcCommands
import io.github.muelli.freistil.protocol.nfc.Libre3NfcException
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import io.github.muelli.freistil.protocol.nfc.Libre3NfcRefusal
import io.github.muelli.freistil.protocol.nfc.Libre3NfcScanResult
import io.github.muelli.freistil.protocol.nfc.Libre3NfcSession
import io.github.muelli.freistil.protocol.nfc.Libre3NfcTransceiver
import java.util.concurrent.atomic.AtomicBoolean

/** What one tag contact produced. */
sealed interface Libre3NfcScanOutcome {

    /** Another scan is running, or one already stored a sensor. Nothing was sent. */
    data object Ignored : Libre3NfcScanOutcome

    /** The sensor was read and stored. */
    data class Stored(val result: Libre3NfcScanResult) : Libre3NfcScanOutcome

    /**
     * The scan failed. [sensorCode] is the code of an activation error answer
     * (Libre3NfcRefusal.errorCode), else null.
     *
     * [sensorEnded] is true when the sensor has ended for good (D83). The user must then use a
     * new sensor, and another scan of this sensor does not help. It is set for a patch info
     * state of 0x05, 0x06 or 0x08, and for an activation error code of 0xB0 or 0xB2.
     */
    data class Failed(
        val failure: Libre3NfcFailure,
        val sensorCode: Int?,
        val sensorEnded: Boolean = false,
    ) : Libre3NfcScanOutcome
}

/**
 * Allows one scan at a time and one stored sensor per reset.
 *
 * The gate is closed after a stored scan, so a second tag cannot replace the PIN.
 * Call [reset] to open it again.
 */
class Libre3NfcScanGate(private val session: Libre3NfcSession) {

    /** True after one scan has stored a sensor. */
    private val finished = AtomicBoolean(false)

    /** True while one tag is being read. */
    private val busy = AtomicBoolean(false)

    /** Opens the gate. A new scan may start. */
    fun reset() {
        finished.set(false)
        busy.set(false)
    }

    /**
     * Runs one scan on [tag].
     *
     * @param tag the link to the tag, or null when the tag is not NFC-V.
     */
    fun handle(tag: Libre3NfcTransceiver?): Libre3NfcScanOutcome {
        if (finished.get() || !busy.compareAndSet(false, true)) {
            Libre3Log.i("${Libre3LogMarkers.NFC}: extra tag ignored")
            return Libre3NfcScanOutcome.Ignored
        }
        if (tag == null) {
            busy.set(false)
            return Libre3NfcScanOutcome.Failed(Libre3NfcFailure.NOT_A_LIBRE3_SENSOR, null)
        }
        var sensorCode: Int? = null
        var endedByState = false
        // First bytes of the last answer, for the log. Later bytes can hold the BLE PIN.
        var answerHead = ""
        return try {
            val result = session.scan { frame ->
                val answer = tag.transceive(frame)
                answerHead = answer.take(ANSWER_HEAD_BYTES).joinToString("") { "%02x".format(it) }
                Libre3NfcRefusal.errorCode(answer)?.let { sensorCode = it }
                val checked = Libre3NfcCommands.checkAnswerFlag(answer)
                if (frame.contentEquals(Libre3NfcCommands.patchInfoFrame())) {
                    // An ended sensor must get no A0 or A8. The throw stops the session here.
                    val state = patchInfoState(checked)
                    if (state != null && state in ENDED_STATES) {
                        endedByState = true
                        throw Libre3NfcException(
                            "sensor has ended, state=0x%02X".format(state),
                            Libre3NfcFailure.SENSOR_REFUSED,
                        )
                    }
                }
                checked
            }
            finished.set(true)
            Libre3NfcScanOutcome.Stored(result)
        } catch (e: Libre3NfcException) {
            // The message is for the log and for support, never for the screen.
            // The sensor code is no secret. Support needs it to read the log.
            val code = sensorCode?.let { ", sensor code 0x%02X".format(it) }.orEmpty()
            Libre3Log.e("${Libre3LogMarkers.ERROR}: NFC scan failed, ${e.message}$code, answer starts $answerHead")
            busy.set(false)
            val codeEnded = sensorCode?.let { it in ENDED_CODES } == true
            Libre3NfcScanOutcome.Failed(e.failure, sensorCode, sensorEnded = endedByState || codeEnded)
        } catch (e: Exception) {
            Libre3Log.e("${Libre3LogMarkers.ERROR}: NFC link failed, ${e.javaClass.simpleName}")
            busy.set(false)
            Libre3NfcScanOutcome.Failed(Libre3NfcFailure.LINK_LOST, null)
        }
    }

    /**
     * The patch info state byte, or null when the answer does not parse.
     * A parse failure is left to the session, which reports it as before.
     */
    private fun patchInfoState(answer: ByteArray): Int? =
        try {
            Libre3NfcCommands.parsePatchInfo(answer).state.toInt() and 0xFF
        } catch (e: Exception) {
            null
        }

    private companion object {
        // Flag, A5 and status byte. The answers carry nothing secret before these.
        const val ANSWER_HEAD_BYTES = 3

        // Expired, terminated, terminated after error (D83): DiaBLE@e6a909c:DiaBLE/Libre3.swift:17-39.
        val ENDED_STATES = setOf(0x05, 0x06, 0x08)

        // Error codes of an ended sensor (D83): DiaBLE@e6a909c:DiaBLE/Libre3.swift:1099-1100, 1110.
        val ENDED_CODES = setOf(0xB0, 0xB2)
    }
}
