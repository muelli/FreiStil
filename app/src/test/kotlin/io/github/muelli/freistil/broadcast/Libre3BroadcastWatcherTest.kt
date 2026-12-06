// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP23, rule 3). Read-only for the implementing worker.
// D71, D86: each new usable live reading goes to the chosen apps once, never an older one.
package io.github.muelli.freistil.broadcast

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.parse.Libre3SensorCondition
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.store.readings.Libre3ReadingsMirrorSource
import io.github.muelli.freistil.store.readings.Libre3StoredReading
import java.util.concurrent.Executor
import org.junit.Test

class Libre3BroadcastWatcherTest {

    private companion object {
        const val SERIAL = "TEST"
        const val T0 = 1_800_000_000_000L
    }

    private class FakeSource : Libre3ReadingsMirrorSource {
        val rows = mutableMapOf<Int, Libre3StoredReading>()
        override fun find(serial: String, lifeCount: Int): Libre3StoredReading? = rows[lifeCount]
        override fun allUsable(): List<Libre3StoredReading> = rows.values.filter { it.usable }
    }

    private class FakeConfig(
        override var enabled: Boolean = true,
        override var packages: Set<String> = setOf("org.example.a", "org.example.b"),
        override var lastSentMs: Long = 0L,
    ) : Libre3BroadcastConfig

    private class FakeSender : Libre3BroadcastSender {
        val sent = mutableListOf<Pair<String, Libre3XdripPayload>>()
        override fun send(packageName: String, payload: Libre3XdripPayload) {
            sent += packageName to payload
        }
    }

    private val source = FakeSource()
    private val config = FakeConfig()
    private val sender = FakeSender()
    private val identity = Libre3SensorIdentity(SERIAL, "AA:BB:CC:DD:EE:FF", ByteArray(4), 42, 0, 60, 20160, T0)

    private fun watcher(c: Libre3BroadcastConfig = config) =
        Libre3BroadcastWatcher(source, c, sender, Executor { it.run() })

    private fun put(lifeCount: Int, usable: Boolean = true) {
        source.rows[lifeCount] =
            Libre3StoredReading(SERIAL, lifeCount, T0 + lifeCount * 60_000L, 120, 1200, "REALTIME", null, 0.5, usable)
    }

    private fun realtime(lifeCount: Int) = Libre3GlucoseReading(
        lifeCount = lifeCount,
        glucoseMgdl = 120,
        uncappedGlucoseMgdl = 120,
        rateOfChangeMgdlPerMinute = 0.5,
        trend = Libre3Trend.STABLE,
        sensorCondition = Libre3SensorCondition.OK,
        dataQualityGood = true,
        actionable = true,
        trendAndStatusByte = 0x0B,
    )

    @Test
    fun aNewUsableReadingGoesToEachChosenApp() {
        put(100)
        watcher().onRealtime(identity, realtime(100))
        assertThat(sender.sent.map { it.first }).containsExactly("org.example.a", "org.example.b")
        val payload = sender.sent.first().second
        assertThat(payload.timeMs).isEqualTo(T0 + 100 * 60_000L)
        assertThat(payload.bgEstimateMgdl).isEqualTo(120.0)
        assertThat(payload.sensorStartedAtMs).isEqualTo(T0)
        assertThat(config.lastSentMs).isEqualTo(T0 + 100 * 60_000L)
    }

    @Test
    fun offByConfigSendsNothing() {
        put(100)
        watcher(FakeConfig(enabled = false)).onRealtime(identity, realtime(100))
        assertThat(sender.sent).isEmpty()
    }

    @Test
    fun noChosenAppSendsNothing() {
        put(100)
        watcher(FakeConfig(packages = emptySet())).onRealtime(identity, realtime(100))
        assertThat(sender.sent).isEmpty()
    }

    @Test
    fun theSameReadingIsSentOnce() {
        put(100)
        val w = watcher()
        w.onRealtime(identity, realtime(100))
        w.onRealtime(identity, realtime(100))
        assertThat(sender.sent).hasSize(2)
    }

    @Test
    fun anOlderReadingIsNotSent() {
        put(100)
        put(99)
        val w = watcher()
        w.onRealtime(identity, realtime(100))
        w.onRealtime(identity, realtime(99))
        assertThat(sender.sent.map { it.second.timeMs }.distinct()).containsExactly(T0 + 100 * 60_000L)
    }

    @Test
    fun theLastSentTimeSurvivesANewWatcher() {
        put(100)
        watcher().onRealtime(identity, realtime(100))
        watcher().onRealtime(identity, realtime(100))
        assertThat(sender.sent).hasSize(2)
    }

    @Test
    fun aReadingThatIsNotUsableIsNotSent() {
        put(100, usable = false)
        watcher().onRealtime(identity, realtime(100))
        assertThat(sender.sent).isEmpty()
        assertThat(config.lastSentMs).isEqualTo(0L)
    }

    @Test
    fun aReadingThatIsNotStoredIsNotSent() {
        watcher().onRealtime(identity, realtime(100))
        assertThat(sender.sent).isEmpty()
    }

    @Test
    fun aFailingSenderDoesNotStopTheOtherApps() {
        put(100)
        val failing = object : Libre3BroadcastSender {
            val sent = mutableListOf<String>()
            override fun send(packageName: String, payload: Libre3XdripPayload) {
                if (packageName == "org.example.a") throw SecurityException("test")
                sent += packageName
            }
        }
        Libre3BroadcastWatcher(source, config, failing, Executor { it.run() }).onRealtime(identity, realtime(100))
        assertThat(failing.sent).containsExactly("org.example.b")
    }
}
