// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP13b, rule 3). Read-only for the implementing worker.
// The import flow: Idle, then Checking while the ZIP is read, then Done, Failed or Unreadable.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Test

class Libre3ImportFlowTest {

    private class TrackedStream : ByteArrayInputStream(ByteArray(4)) {
        var closed = false
        override fun close() {
            closed = true
            super.close()
        }
    }

    private var imported = false
    private val seenDuringImport = mutableListOf<Libre3ImportState>()

    private fun flow(result: (InputStream) -> Libre3ImportResult): Libre3ImportFlow {
        lateinit var flow: Libre3ImportFlow
        flow = Libre3ImportFlow(
            importZip = { stream ->
                seenDuringImport += flow.state.value
                result(stream)
            },
            imported = { imported },
        )
        return flow
    }

    @Test
    fun theFlowStartsIdleWithTheImportState() {
        imported = true
        assertThat(flow { Libre3ImportResult.Done }.state.value).isEqualTo(Libre3ImportState.Idle(imported = true))
    }

    @Test
    fun theStateIsCheckingWhileTheZipIsRead() {
        val flow = flow { Libre3ImportResult.Done }
        flow.import { TrackedStream() }
        assertThat(seenDuringImport).containsExactly(Libre3ImportState.Checking)
    }

    @Test
    fun aGoodZipGivesDoneAndTheStreamIsClosed() {
        val stream = TrackedStream()
        val flow = flow { Libre3ImportResult.Done }
        flow.import { stream }
        assertThat(flow.state.value).isEqualTo(Libre3ImportState.Done)
        assertThat(stream.closed).isTrue()
    }

    @Test
    fun aRejectedZipGivesFailedWithTheResult() {
        val stream = TrackedStream()
        val flow = flow { Libre3ImportResult.Mismatch(listOf("a.bin")) }
        flow.import { stream }
        assertThat(flow.state.value).isEqualTo(Libre3ImportState.Failed(Libre3ImportResult.Mismatch(listOf("a.bin"))))
        assertThat(stream.closed).isTrue()
    }

    @Test
    fun noStreamIsUnreadable() {
        val flow = flow { Libre3ImportResult.Done }
        flow.import { null }
        assertThat(flow.state.value).isEqualTo(Libre3ImportState.Unreadable)
    }

    @Test
    fun anErrorWhenOpeningIsUnreadable() {
        val flow = flow { Libre3ImportResult.Done }
        flow.import { throw IOException("gone") }
        assertThat(flow.state.value).isEqualTo(Libre3ImportState.Unreadable)
    }

    @Test
    fun anErrorWhileReadingIsUnreadable() {
        val stream = TrackedStream()
        val flow = flow { throw IOException("cut") }
        flow.import { stream }
        assertThat(flow.state.value).isEqualTo(Libre3ImportState.Unreadable)
        assertThat(stream.closed).isTrue()
    }

    @Test
    fun resetReadsTheImportStateAgain() {
        val flow = flow { Libre3ImportResult.Done }
        flow.import { TrackedStream() }
        imported = true
        flow.reset()
        assertThat(flow.state.value).isEqualTo(Libre3ImportState.Idle(imported = true))
    }
}
