// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP22b, rule 3). Read-only for the implementing worker.
// D64: one copy per process; a restart after success (D35); no copy applies means try again later.
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3ProviderCopyTest {

    private var copies = 0
    private var restarts = 0

    private fun copyGiving(vararg results: Libre3ImportResult?): Libre3ProviderCopy {
        val queue = ArrayDeque(results.toList())
        return Libre3ProviderCopy(
            copy = {
                copies++
                queue.removeFirst()
            },
            restart = { restarts++ },
        )
    }

    @Test
    fun noCopyAppliesMeansNoRestartAndALaterTry() {
        val flow = copyGiving(null, null)
        flow.check()
        flow.check()
        assertThat(copies).isEqualTo(2)
        assertThat(restarts).isEqualTo(0)
    }

    @Test
    fun doneRestartsOnceAndStopsCopying() {
        val flow = copyGiving(Libre3ImportResult.Done)
        flow.check()
        flow.check()
        assertThat(copies).isEqualTo(1)
        assertThat(restarts).isEqualTo(1)
    }

    @Test
    fun aFailureDoesNotRestartAndIsNotTriedAgain() {
        val flow = copyGiving(Libre3ImportResult.Mismatch(listOf("x.bin")))
        flow.check()
        flow.check()
        assertThat(copies).isEqualTo(1)
        assertThat(restarts).isEqualTo(0)
    }

    @Test
    fun theProviderInstalledLaterIsUsed() {
        val flow = copyGiving(null, Libre3ImportResult.Done)
        flow.check()
        flow.check()
        flow.check()
        assertThat(copies).isEqualTo(2)
        assertThat(restarts).isEqualTo(1)
    }

    @Test
    fun parallelChecksCopyOnlyOnce() {
        val flow = Libre3ProviderCopy(
            copy = {
                copies++
                Thread.sleep(50)
                Libre3ImportResult.Done
            },
            restart = { restarts++ },
        )
        val threads = List(4) { Thread { flow.check() } }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        assertThat(copies).isEqualTo(1)
        assertThat(restarts).isEqualTo(1)
    }
}
