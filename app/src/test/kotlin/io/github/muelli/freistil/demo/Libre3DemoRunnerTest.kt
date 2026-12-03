// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP25c, rule 3). Read-only for the implementing worker.
package io.github.muelli.freistil.demo

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class Libre3DemoRunnerTest {

    private companion object {
        const val T0 = 1_780_000_000_000L
        const val MIN = 60_000L
    }

    private val prefs = RuntimeEnvironment.getApplication()
        .getSharedPreferences(Libre3DemoRunner.PREFS_NAME, Context.MODE_PRIVATE)
    private val stored = mutableSetOf<Pair<String, Int>>()
    private val published = mutableListOf<Libre3WarmupState>()

    private val runner = Libre3DemoRunner(
        prefs,
        Libre3DemoFeeder(
            sink = { serial, _, _, _, reading -> stored.add(serial to reading.lifeCount) },
            newestLifeCount = { serial -> stored.filter { it.first == serial }.maxOfOrNull { it.second } },
            zone = ZoneId.of("Europe/Berlin"),
        ),
        publish = { published += it },
    )

    @Test
    fun theFirstCallStoresTheAnchor() {
        assertThat(runner.anchor(T0)).isEqualTo(T0)
        assertThat(runner.anchor(T0 + 99 * MIN)).isEqualTo(T0)
        assertThat(prefs.getLong(Libre3DemoRunner.KEY_ANCHOR, 0)).isEqualTo(T0)
    }

    @Test
    fun tickFillsTheStoreAndPublishesThePhase() {
        val first = runner.tick(T0)
        assertThat(first).isGreaterThan(14 * 24 * 60 - 2 * 60)
        assertThat(published.last().phase).isEqualTo(Libre3WarmupState.Phase.READY)
        assertThat(runner.tick(T0)).isEqualTo(0)
        assertThat(runner.tick(T0 + 3 * MIN)).isEqualTo(3)
        assertThat(published).hasSize(3)
    }

    @Test
    fun theAnchorSurvivesANewRunner() {
        runner.anchor(T0)
        val again = Libre3DemoRunner(prefs, Libre3DemoFeeder({ _, _, _, _, _ -> true }, { null }, ZoneId.of("UTC")), {})
        assertThat(again.anchor(T0 + 5 * MIN)).isEqualTo(T0)
    }
}
