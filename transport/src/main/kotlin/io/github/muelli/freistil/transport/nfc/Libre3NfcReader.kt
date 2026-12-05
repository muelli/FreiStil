// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/androidMain/kotlin/app/aaps/plugins/libre3/nfc/Libre3NfcReader.kt: tag logic moved to Libre3NfcScanGate.
package io.github.muelli.freistil.transport.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.NfcV
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.Libre3LogMarkers
import io.github.muelli.freistil.protocol.nfc.Libre3NfcFailure
import io.github.muelli.freistil.protocol.nfc.Libre3NfcScanResult
import io.github.muelli.freistil.protocol.nfc.Libre3NfcTransceiver
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Android side of the NFC step: turns reader mode on while a screen is in front of the user, and
 * runs one [Libre3NfcSession] on the tag that is found.
 *
 * ⚠️ ASYNC IMPACT: Android calls back on a binder thread. The tag work is moved to one dedicated
 * thread, so it never runs on the main thread and never on the Bluetooth executor. A tag link must
 * not be shared between threads.
 *
 * The reader is on only while the screen is resumed, and it is turned off after the first
 * successful scan so a second A8 cannot replace the PIN. [disable] is also called when the
 * screen pauses, so a phone in a pocket does not keep scanning.
 */
class Libre3NfcReader(private val gate: Libre3NfcScanGate) {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "libre3-nfc").apply { isDaemon = true }
    }

    @Volatile
    private var adapter: NfcAdapter? = null

    /**
     * Turns reader mode on for [activity].
     *
     * @param onResult called on the main thread when a sensor was read and stored.
     * @param onError called on the main thread when the scan failed, with the reason the screen
     *   should translate, the code of the sensor's error answer or null, and whether the sensor
     *   has ended (D83). An ended sensor needs a new sensor, so a new scan does not help.
     *   Details for support stay in the log.
     * @return false when this phone has no NFC or NFC is switched off, so the screen can say so.
     */
    fun enable(
        activity: Activity,
        onResult: (Libre3NfcScanResult) -> Unit,
        onError: (Libre3NfcFailure, Int?, Boolean) -> Unit,
    ): Boolean {
        val nfcAdapter = NfcAdapter.getDefaultAdapter(activity) ?: return false
        if (!nfcAdapter.isEnabled) return false
        gate.reset()
        adapter = nfcAdapter
        nfcAdapter.enableReaderMode(
            activity,
            { tag -> executor.execute { handleTag(activity, tag, onResult, onError) } },
            NfcAdapter.FLAG_READER_NFC_V or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
            null,
        )
        Libre3Log.i("${Libre3LogMarkers.NFC}: reader on")
        return true
    }

    /** Turns reader mode off again. Safe to call more than once. */
    fun disable(activity: Activity) {
        adapter?.let {
            try {
                it.disableReaderMode(activity)
            } catch (e: Exception) {
                Libre3Log.w("${Libre3LogMarkers.NFC}: reader could not be turned off, ${e.javaClass.simpleName}")
            }
        }
        adapter = null
        Libre3Log.i("${Libre3LogMarkers.NFC}: reader off")
    }

    /**
     * Releases the NFC thread. The screen that created this reader must call it when it is
     * destroyed, otherwise every new screen leaves one more thread behind.
     */
    fun shutdown() {
        executor.shutdown()
    }

    private fun handleTag(
        activity: Activity,
        tag: Tag,
        onResult: (Libre3NfcScanResult) -> Unit,
        onError: (Libre3NfcFailure, Int?, Boolean) -> Unit,
    ) {
        val nfcV = NfcV.get(tag)
        if (nfcV == null) {
            deliver(activity, gate.handle(null), onResult, onError)
            return
        }
        try {
            nfcV.connect()
        } catch (e: Exception) {
            Libre3Log.e("${Libre3LogMarkers.ERROR}: NFC link failed, ${e.javaClass.simpleName}")
            deliver(activity, Libre3NfcScanOutcome.Failed(Libre3NfcFailure.LINK_LOST, null), onResult, onError)
            closeTag(nfcV)
            return
        }
        val outcome = try {
            gate.handle(Libre3NfcTransceiver { frame -> nfcV.transceive(frame) })
        } finally {
            closeTag(nfcV)
        }
        deliver(activity, outcome, onResult, onError)
    }

    private fun deliver(
        activity: Activity,
        outcome: Libre3NfcScanOutcome,
        onResult: (Libre3NfcScanResult) -> Unit,
        onError: (Libre3NfcFailure, Int?, Boolean) -> Unit,
    ) {
        when (outcome) {
            is Libre3NfcScanOutcome.Stored -> deliverOnMain(activity) {
                // The reader is turned off on the main thread before the screen is told, so a second
                // A8 cannot start while the first result is still being stored.
                disable(activity)
                onResult(outcome.result)
            }
            is Libre3NfcScanOutcome.Failed -> deliverOnMain(activity) {
                onError(outcome.failure, outcome.sensorCode, outcome.sensorEnded)
            }
            Libre3NfcScanOutcome.Ignored -> Unit
        }
    }

    private fun closeTag(nfcV: NfcV) {
        try {
            nfcV.close()
        } catch (e: Exception) {
            Libre3Log.w("${Libre3LogMarkers.NFC}: tag could not be closed, ${e.javaClass.simpleName}")
        }
    }

    private fun deliverOnMain(activity: Activity, action: () -> Unit) {
        if (activity.isDestroyed) return
        activity.runOnUiThread {
            if (!activity.isDestroyed) action()
        }
    }
}
