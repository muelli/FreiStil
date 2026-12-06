// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP35, rule 3). Read-only for the implementing worker.
// D94: rememberRefreshed loads at once, then again after each period. A new key loads at once and
// clears the old value. A periodic load keeps the old value until the new one comes.
package io.github.muelli.freistil.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3RefreshedTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        const val PERIOD = 15_000L
    }

    private var loads = 0
    private var key by mutableStateOf("a")
    private var shown by mutableStateOf(true)

    // Loads from this number on wait for the gate.
    private var gateFrom = Int.MAX_VALUE
    private val gate = CompletableDeferred<Unit>()

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            if (shown) {
                val value = rememberRefreshed(key, periodMs = PERIOD, context = EmptyCoroutineContext) {
                    loads++
                    if (loads >= gateFrom) gate.await()
                    "$key$loads"
                }
                Text(value ?: "none")
            }
        }
        frame()
    }

    private fun frame() = compose.mainClock.advanceTimeByFrame()

    // Sends a test write to Compose.
    private fun change(write: () -> Unit) {
        write()
        Snapshot.sendApplyNotifications()
        frame()
        frame()
    }

    private fun advance(ms: Long) {
        compose.mainClock.advanceTimeBy(ms)
        frame()
    }

    private fun showsText(text: String) = compose.onNodeWithText(text).assertExists()

    @Test
    fun theFirstLoadRunsAtOnce() {
        show()
        showsText("a1")
        assertThat(loads).isEqualTo(1)
    }

    @Test
    fun nothingLoadsBeforeThePeriodEnds() {
        show()
        advance(PERIOD - 1_000)
        assertThat(loads).isEqualTo(1)
    }

    @Test
    fun itLoadsAgainAfterEachPeriod() {
        show()
        advance(PERIOD)
        showsText("a2")
        advance(PERIOD)
        showsText("a3")
    }

    @Test
    fun aNewKeyLoadsAtOnceAndRestartsThePeriod() {
        show()
        advance(PERIOD / 2)
        change { key = "b" }
        showsText("b2")
        advance(PERIOD / 2 + 1_000)
        assertThat(loads).isEqualTo(2)
        advance(PERIOD / 2)
        showsText("b3")
    }

    @Test
    fun aPeriodicLoadKeepsTheOldValueUntilTheNewOneComes() {
        gateFrom = 2
        show()
        advance(PERIOD)
        assertThat(loads).isEqualTo(2)
        showsText("a1")
        gate.complete(Unit)
        frame()
        showsText("a2")
    }

    @Test
    fun aNewKeyClearsTheOldValue() {
        gateFrom = 2
        show()
        change { key = "b" }
        showsText("none")
        gate.complete(Unit)
        frame()
        showsText("b2")
    }

    @Test
    fun leavingTheScreenStopsTheLoads() {
        show()
        change { shown = false }
        advance(3 * PERIOD)
        assertThat(loads).isEqualTo(1)
    }
}
