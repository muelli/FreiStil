// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP10c, rule 3). State-machine tests of the adapted driver with a fake session and link.
package io.github.muelli.freistil.protocol

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.crypto.Libre3DataPlaneCrypto
import io.github.muelli.freistil.protocol.crypto.Libre3KeyMaterialCheck
import io.github.muelli.freistil.protocol.crypto.Libre3SessionMaterial
import io.github.muelli.freistil.protocol.gatt.Libre3GattClient
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.identity.Libre3SensorPrefs
import io.github.muelli.freistil.protocol.identity.Libre3SensorStore
import io.github.muelli.freistil.protocol.identity.Libre3SessionKeys
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseFrameAssembler
import io.github.muelli.freistil.protocol.reconnect.Libre3ReconnectPolicy
import io.github.muelli.freistil.protocol.reconnect.Libre3ScanBudget
import io.github.muelli.freistil.protocol.session.Libre3BleSession
import io.github.muelli.freistil.protocol.session.Libre3DisconnectPolicy
import io.github.muelli.freistil.protocol.session.Libre3DriverSession
import io.github.muelli.freistil.protocol.session.Libre3MacArbiter
import io.github.muelli.freistil.protocol.session.Libre3PairingBlockFactory
import io.github.muelli.freistil.protocol.session.Libre3StartRefusal
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class Libre3CgmDriverRealTest {

    private val mac = "AA:BB:CC:DD:EE:FF"

    private class MemoryPrefs : Libre3SensorPrefs {
        val values = HashMap<String, Any?>()
        override fun getString(key: String) = synchronized(values) { values[key] as String? }
        override fun getInt(key: String, defaultValue: Int) = synchronized(values) { values[key] as Int? ?: defaultValue }
        override fun getLong(key: String, defaultValue: Long) = synchronized(values) { values[key] as Long? ?: defaultValue }
        override fun getBoolean(key: String, defaultValue: Boolean) =
            synchronized(values) { values[key] as Boolean? ?: defaultValue }
        override fun editAndWait(block: Libre3SensorPrefs.Editor.() -> Unit): Boolean {
            edit(block)
            return true
        }
        override fun edit(block: Libre3SensorPrefs.Editor.() -> Unit) = synchronized(values) {
            object : Libre3SensorPrefs.Editor {
                override fun putString(key: String, value: String?) { values[key] = value }
                override fun putInt(key: String, value: Int) { values[key] = value }
                override fun putLong(key: String, value: Long) { values[key] = value }
                override fun putBoolean(key: String, value: Boolean) { values[key] = value }
                override fun remove(key: String) { values.remove(key) }
                override fun clear() = values.clear()
            }.block()
        }
    }

    /** A link that is up after connect. A drop wakes the reader with an empty piece. */
    class FakeGatt : Libre3GattClient {
        @Volatile var connected = false
        val events = LinkedBlockingQueue<Pair<String, ByteArray>>()
        val writes = CopyOnWriteArrayList<Pair<String, ByteArray>>()
        override fun connect(deviceAddress: String) { connected = true }
        override fun disconnect() = drop()
        fun drop() {
            connected = false
            events.offer("" to ByteArray(0))
        }
        override fun isConnected() = connected
        override fun setNotify(characteristic: String, enabled: Boolean) = true
        override fun write(characteristic: String, payload: ByteArray) { writes.add(characteristic to payload) }
        override fun writeRaw(characteristic: String, payload: ByteArray) { writes.add(characteristic to payload) }
        override fun awaitNotifyRaw(characteristic: String, timeoutMs: Long): ByteArray? = null
        override fun awaitNotify(characteristic: String, exactly: Int, timeoutMs: Long): ByteArray? = null
        override fun awaitDataPlaneNotify(timeoutMs: Long): Pair<String, ByteArray>? =
            events.poll(minOf(timeoutMs, 200), TimeUnit.MILLISECONDS)
    }

    class FakeSession(private val result: Libre3BleSession.Result, private val gatt: FakeGatt) : Libre3DriverSession {
        val closed = CopyOnWriteArrayList<Libre3DisconnectPolicy.Reason>()
        @Volatile var firstPairArgument: Boolean? = null
        override val glucoseFrames = Libre3GlucoseFrameAssembler()
        override fun open(firstPairAvailable: Boolean): Libre3BleSession.Result {
            firstPairArgument = firstPairAvailable
            if (result is Libre3BleSession.Result.Up) gatt.connect(MAC)
            return result
        }
        override fun dataPlaneCrypto() = Libre3DataPlaneCrypto(ByteArray(16) { it.toByte() }, ByteArray(8) { (it + 1).toByte() })
        override fun close(reason: Libre3DisconnectPolicy.Reason) {
            closed.add(reason)
            gatt.drop()
        }
    }

    private sealed interface Event {
        data class Session(val up: Boolean, val reason: String?) : Event
        data class Error(val message: String, val fatal: Boolean) : Event
        data class Warmup(val phase: Libre3WarmupState.Phase) : Event
    }

    private val events = LinkedBlockingQueue<Event>()
    private val watcher = object : Libre3GlucoseWatcher {
        override fun onWarmup(state: Libre3WarmupState) { events.add(Event.Warmup(state.phase)) }
        override fun onGlucose(sample: Libre3GlucoseSample) {}
        override fun onSession(up: Boolean, reason: String?) { events.add(Event.Session(up, reason)) }
        override fun onError(message: String, fatal: Boolean) { events.add(Event.Error(message, fatal)) }
    }

    private val prefs = MemoryPrefs()
    private val gatts = CopyOnWriteArrayList<FakeGatt>()
    private val sessions = CopyOnWriteArrayList<FakeSession>()
    private val sleeps = CopyOnWriteArrayList<Long>()
    private val now = AtomicLong(1_000_000L)
    private val results = LinkedBlockingQueue<Libre3BleSession.Result>()
    private lateinit var driver: Libre3CgmDriverReal

    private val platform = object : Libre3Platform {
        override fun sensorPrefs(fileName: String): Libre3SensorPrefs = prefs
        override fun gattClient(): Libre3GattClient = FakeGatt().also { gatts.add(it) }
    }

    private val up = Libre3BleSession.Result.Up(
        material = Libre3SessionMaterial(phoneR2 = ByteArray(16), sensorR1 = ByteArray(16), kEnc = ByteArray(16), ivEnc = ByteArray(8)),
    )

    @BeforeEach
    fun setUp() {
        Libre3ScanBudget.reset()
        Libre3MacArbiter.reset()
        val identity = Libre3SensorIdentity(
            serialNumber = "SERIAL0001", bleAddress = mac, blePin = byteArrayOf(1, 2, 3, 4), receiverId = 7,
            generation = 1, warmupMinutes = 60, wearDurationMinutes = 20160, activatedAtMs = 500_000L,
        )
        assertThat(Libre3SensorStore(prefs).adopt(identity, Libre3SessionKeys(ByteArray(16), null, null))).isTrue()
        driver = Libre3CgmDriverReal(
            pairingBlocks = Libre3PairingBlockFactory { error("not used with a fake session") },
            sessionFactory = { client, _ ->
                val result = results.poll() ?: Libre3BleSession.Result.Failed("no result queued", false)
                FakeSession(result, client as FakeGatt).also { sessions.add(it) }
            },
            clock = { now.get() },
            sleeper = { ms -> sleeps.add(ms); now.addAndGet(ms) },
        )
        driver.attach(platform)
        driver.addWatcher(watcher)
    }

    @AfterEach
    fun tearDown() {
        driver.shutdown()
        Libre3ScanBudget.reset()
        Libre3MacArbiter.reset()
    }

    private fun <T : Event> await(type: Class<T>, match: (T) -> Boolean = { true }): T {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            val event = events.poll(100, TimeUnit.MILLISECONDS) ?: continue
            if (type.isInstance(event) && match(type.cast(event))) return type.cast(event)
        }
        error("no ${type.simpleName} event within 5 s")
    }

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "condition not met within 5 s" }
            Thread.sleep(10)
        }
    }

    @Test
    fun aStoredSensorConnectsAndTheSessionIsUp() {
        results.add(up)
        driver.connect(mac)
        await(Event.Warmup::class.java) { it.phase == Libre3WarmupState.Phase.CONNECTING }
        await(Event.Session::class.java) { it.up }
        assertThat(driver.isSessionUp()).isTrue()
        assertThat(driver.ownsSensor(mac)).isTrue()
    }

    @Test
    fun theFirstPairingAsksTheKeyMaterialCheck() {
        results.add(up)
        driver.connect(mac)
        await(Event.Session::class.java) { it.up }
        assertThat(sessions.single().firstPairArgument).isEqualTo(Libre3KeyMaterialCheck.firstPairAvailable())
    }

    @Test
    fun aRefusalIsFinalAndNotRetried() {
        results.add(Libre3BleSession.Result.Refused(Libre3StartRefusal.FIRST_PAIR_NOT_AVAILABLE))
        driver.connect(mac)
        val error = await(Event.Error::class.java)
        assertThat(error.fatal).isTrue()
        assertThat(driver.warmupState().phase).isEqualTo(Libre3WarmupState.Phase.FAILED)
        Thread.sleep(300)
        assertThat(sessions).hasSize(1)
        assertThat(sleeps).isEmpty()
    }

    @Test
    fun aFailedAttemptIsRetriedAfterThePolicyDelay() {
        results.add(Libre3BleSession.Result.Failed("timeout", handshakeReached = false))
        results.add(up)
        driver.connect(mac)
        await(Event.Error::class.java) { !it.fatal }
        await(Event.Session::class.java) { it.up }
        assertThat(sleeps.first()).isEqualTo(Libre3ReconnectPolicy.nextDelayMs(1))
        assertThat(sessions).hasSize(2)
    }

    @Test
    fun disconnectDropsTheLinkAndWritesNothingToTheSensor() {
        results.add(up)
        driver.connect(mac)
        await(Event.Session::class.java) { it.up }
        driver.disconnect()
        await(Event.Session::class.java) { !it.up && it.reason == Libre3DisconnectPolicy.Reason.USER_DISCONNECTED.name }
        assertThat(sessions.single().closed).containsExactly(Libre3DisconnectPolicy.Reason.USER_DISCONNECTED)
        assertThat(gatts.flatMap { it.writes }).isEmpty()
        assertThat(driver.warmupState().phase).isEqualTo(Libre3WarmupState.Phase.IDLE)
        assertThat(Libre3MacArbiter.ownerOf(mac)).isNull()
        Thread.sleep(300)
        assertThat(sessions).hasSize(1)
    }

    @Test
    fun aLostLinkIsReopenedAfterThePolicyDelay() {
        results.add(up)
        results.add(up)
        driver.connect(mac)
        await(Event.Session::class.java) { it.up }
        gatts.single().drop()
        await(Event.Session::class.java) { !it.up && it.reason == Libre3DisconnectPolicy.Reason.LINK_LOST.name }
        await(Event.Session::class.java) { it.up }
        assertThat(sessions).hasSize(2)
        assertThat(sleeps.first()).isEqualTo(Libre3ReconnectPolicy.nextDelayMs(1))
        assertThat(gatts.flatMap { it.writes }).isEmpty()
    }

    @Test
    fun aSensorThatAnotherOwnerHoldsIsRefused() {
        assertThat(Libre3MacArbiter.claim(mac, "someone-else")).isTrue()
        results.add(up)
        driver.connect(mac)
        val error = await(Event.Error::class.java)
        assertThat(error.fatal).isTrue()
        assertThat(sessions).isEmpty()
    }

    @Test
    fun aFullScanBudgetWaitsUntilTheNextStartIsAllowed() {
        while (Libre3ScanBudget.tryAcquire(now.get())) { /* fill the window */ }
        val expectedWait = Libre3ScanBudget.waitMsUntilNextStart(now.get())
        results.add(up)
        driver.connect(mac)
        await(Event.Session::class.java) { it.up }
        assertThat(sleeps.first()).isEqualTo(expectedWait)
    }

    @Test
    fun shutdownReleasesTheSensorAndEndsTheDriver() {
        results.add(up)
        driver.connect(mac)
        await(Event.Session::class.java) { it.up }
        driver.shutdown()
        awaitCondition { driver.isShutDown() }
        assertThat(Libre3MacArbiter.ownerOf(mac)).isNull()
        assertThat(sessions.single().closed).containsExactly(Libre3DisconnectPolicy.Reason.USER_STOPPED_PLUGIN)
        assertThat(gatts.flatMap { it.writes }).isEmpty()
    }

    private companion object {
        const val MAC = "AA:BB:CC:DD:EE:FF"
    }
}
