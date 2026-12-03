// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP10c2, rule 3). Read-only for the implementing worker.
// The read loop: data watcher, historical and clinical channels, backfill (D44, D45), watchdog (D43).
package io.github.muelli.freistil.protocol

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.backfill.Libre3BackfillCursor
import io.github.muelli.freistil.protocol.backfill.Libre3BackfillLog
import io.github.muelli.freistil.protocol.backfill.Libre3BackfillState
import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalPage
import io.github.muelli.freistil.protocol.control.Libre3PatchControlCommand
import io.github.muelli.freistil.protocol.crypto.Libre3DataPlaneCrypto
import io.github.muelli.freistil.protocol.crypto.Libre3PacketKind
import io.github.muelli.freistil.protocol.crypto.Libre3SessionMaterial
import io.github.muelli.freistil.protocol.gatt.Libre3BluetoothUuids
import io.github.muelli.freistil.protocol.gatt.Libre3GattClient
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.identity.Libre3SensorPrefs
import io.github.muelli.freistil.protocol.identity.Libre3SensorStore
import io.github.muelli.freistil.protocol.identity.Libre3SessionKeys
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseFrameAssembler
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseParser
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading
import io.github.muelli.freistil.protocol.reconnect.Libre3ScanBudget
import io.github.muelli.freistil.protocol.session.Libre3BleSession
import io.github.muelli.freistil.protocol.session.Libre3DisconnectPolicy
import io.github.muelli.freistil.protocol.session.Libre3DriverSession
import io.github.muelli.freistil.protocol.session.Libre3MacArbiter
import io.github.muelli.freistil.protocol.session.Libre3NoDataWatchdog
import io.github.muelli.freistil.protocol.session.Libre3PairingBlockFactory
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class Libre3CgmDriverDataTest {

    private val mac = "AA:BB:CC:DD:EE:FF"
    private val serial = "SERIAL0001"
    private val crypto = Libre3DataPlaneCrypto(ByteArray(16) { it.toByte() }, ByteArray(8) { (it + 1).toByte() })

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

    private class FakeGatt : Libre3GattClient {
        @Volatile var connected = false
        @Volatile var failWrites = false
        val disconnects = AtomicInteger()
        val events = LinkedBlockingQueue<Pair<String, ByteArray>>()
        val writes = CopyOnWriteArrayList<Pair<String, ByteArray>>()
        override fun connect(deviceAddress: String) { connected = true }
        override fun disconnect() {
            disconnects.incrementAndGet()
            drop()
        }
        fun drop() {
            connected = false
            events.offer("" to ByteArray(0))
        }
        override fun isConnected() = connected
        override fun setNotify(characteristic: String, enabled: Boolean) = true
        override fun write(characteristic: String, payload: ByteArray) { writes.add(characteristic to payload) }
        override fun writeRaw(characteristic: String, payload: ByteArray) {
            writes.add(characteristic to payload)
            if (failWrites) throw IllegalStateException("write refused")
        }
        override fun awaitNotifyRaw(characteristic: String, timeoutMs: Long): ByteArray? = null
        override fun awaitNotify(characteristic: String, exactly: Int, timeoutMs: Long): ByteArray? = null
        override fun awaitDataPlaneNotify(timeoutMs: Long): Pair<String, ByteArray>? =
            events.poll(minOf(timeoutMs, 100), TimeUnit.MILLISECONDS)
    }

    private inner class FakeSession(private val gatt: FakeGatt) : Libre3DriverSession {
        override val glucoseFrames = Libre3GlucoseFrameAssembler()
        override fun open(firstPairAvailable: Boolean): Libre3BleSession.Result {
            gatt.connect(mac)
            return Libre3BleSession.Result.Up(
                Libre3SessionMaterial(phoneR2 = ByteArray(16), sensorR1 = ByteArray(16), kEnc = ByteArray(16), ivEnc = ByteArray(8)),
            )
        }
        override fun dataPlaneCrypto() = crypto
        override fun close(reason: Libre3DisconnectPolicy.Reason) = gatt.drop()
    }

    /** The store side of the backfill: stored life counts and the cursor, in memory. */
    private class MemoryBackfillState(var newest: Int?, var cursor: Libre3BackfillCursor?) : Libre3BackfillState {
        val saved = CopyOnWriteArrayList<Libre3BackfillCursor>()
        override fun newestStoredLifeCount(serial: String): Int? = newest
        override fun loadCursor(serial: String): Libre3BackfillCursor? = cursor
        override fun saveCursor(serial: String, cursor: Libre3BackfillCursor) {
            saved.add(cursor)
            this.cursor = cursor
        }
    }

    private val realtime = CopyOnWriteArrayList<Libre3GlucoseReading>()
    private val clinical = CopyOnWriteArrayList<Libre3ClinicalRecord>()
    private val pages = CopyOnWriteArrayList<Libre3HistoricalPage>()
    private val sessionEvents = LinkedBlockingQueue<Pair<Boolean, String?>>()
    private val samples = CopyOnWriteArrayList<Libre3GlucoseSample>()

    private val prefs = MemoryPrefs()
    private val gatts = CopyOnWriteArrayList<FakeGatt>()
    private val now = AtomicLong(1_000_000L)
    private var driver: Libre3CgmDriverReal? = null

    private val platform = object : Libre3Platform {
        override fun sensorPrefs(fileName: String): Libre3SensorPrefs = prefs
        override fun gattClient(): Libre3GattClient = FakeGatt().also { gatts.add(it) }
    }

    @BeforeEach
    fun setUp() {
        Libre3ScanBudget.reset()
        Libre3MacArbiter.reset()
        val identity = Libre3SensorIdentity(
            serialNumber = serial, bleAddress = mac, blePin = byteArrayOf(1, 2, 3, 4), receiverId = 7,
            generation = 1, warmupMinutes = 60, wearDurationMinutes = 20160, activatedAtMs = 500_000L,
        )
        assertThat(Libre3SensorStore(prefs).adopt(identity, Libre3SessionKeys(ByteArray(16), null, null))).isTrue()
    }

    @AfterEach
    fun tearDown() {
        driver?.shutdown()
        Libre3ScanBudget.reset()
        Libre3MacArbiter.reset()
    }

    /** Starts a driver and waits until its first session is up. The data watcher can store readings. */
    private fun startDriver(state: Libre3BackfillState?, storeRealtime: (Int) -> Unit = {}): FakeGatt {
        val d = Libre3CgmDriverReal(
            pairingBlocks = Libre3PairingBlockFactory { error("not used with a fake session") },
            sessionFactory = { client, _ -> FakeSession(client as FakeGatt) },
            clock = { now.get() },
            sleeper = { ms -> now.addAndGet(ms) },
            backfillState = state,
        )
        driver = d
        d.attach(platform)
        d.addWatcher(object : Libre3GlucoseWatcher {
            override fun onWarmup(state: Libre3WarmupState) {}
            override fun onGlucose(sample: Libre3GlucoseSample) { samples.add(sample) }
            override fun onSession(up: Boolean, reason: String?) { sessionEvents.add(up to reason) }
            override fun onError(message: String, fatal: Boolean) {}
        })
        d.addDataWatcher(object : Libre3DataWatcher {
            override fun onRealtime(identity: Libre3SensorIdentity, reading: Libre3GlucoseReading) {
                assertThat(identity.serialNumber).isEqualTo(serial)
                storeRealtime(reading.lifeCount)
                realtime.add(reading)
            }
            override fun onClinical(identity: Libre3SensorIdentity, record: Libre3ClinicalRecord) { clinical.add(record) }
            override fun onHistoricalPage(identity: Libre3SensorIdentity, page: Libre3HistoricalPage) { pages.add(page) }
        })
        d.connect(mac)
        awaitSession(up = true)
        // Give the read loop time to start its watchdog before a test moves the fake clock.
        Thread.sleep(200)
        return gatts.last()
    }

    private fun awaitSession(up: Boolean, reason: String? = null) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            val event = sessionEvents.poll(50, TimeUnit.MILLISECONDS) ?: continue
            if (event.first == up && (reason == null || event.second == reason)) return
        }
        error("no session event up=$up reason=$reason within 5 s")
    }

    private fun awaitCondition(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "$what not met within 5 s" }
            Thread.sleep(10)
        }
    }

    /** Layout of the glucose plaintext as in the ported Libre3GlucoseParserTest (reading builder). */
    private fun glucosePlaintext(lifeCount: Int, mgdl: Int = 100): ByteArray {
        val out = ByteArray(Libre3GlucoseParser.PLAINTEXT_SIZE)
        fun putU16(offset: Int, value: Int) {
            out[offset] = (value and 0xFF).toByte()
            out[offset + 1] = ((value shr 8) and 0xFF).toByte()
        }
        putU16(0, lifeCount)
        putU16(2, mgdl and 0x1FFF)
        putU16(4, 50)
        out[14] = (3 or 0x08).toByte()
        putU16(15, mgdl)
        return out
    }

    private var nextSequence = 1

    /** A frame as the sensor sends it: ciphertext, tag, packet number little endian. */
    private fun frame(plaintext: ByteArray, kind: Libre3PacketKind): ByteArray {
        val sequence = nextSequence++
        return crypto.encrypt(plaintext, sequence, kind) + byteArrayOf((sequence and 0xFF).toByte(), (sequence shr 8).toByte())
    }

    private fun sendGlucose(gatt: FakeGatt, lifeCount: Int) =
        gatt.events.offer(Libre3BluetoothUuids.GLUCOSE_DATA to frame(glucosePlaintext(lifeCount), Libre3PacketKind.KIND_3))

    /** The command inside a patch-control write, read back with the session crypto (kind 0). */
    private fun commandOf(write: ByteArray): Pair<ByteArray, Int> {
        val sequence = (write[write.size - 2].toInt() and 0xFF) or ((write[write.size - 1].toInt() and 0xFF) shl 8)
        return crypto.decrypt(write.copyOfRange(0, write.size - 2), sequence, Libre3PacketKind.KIND_0) to sequence
    }

    private fun patchControlWrites(gatt: FakeGatt) = gatt.writes.filter { it.first == Libre3BluetoothUuids.PATCH_CONTROL }

    @Test
    fun realtimeReadingsReachTheDataWatcherAlsoDuringWarmUp() {
        val gatt = startDriver(state = null)
        sendGlucose(gatt, lifeCount = 30)
        awaitCondition("realtime reading") { realtime.size == 1 }
        assertThat(realtime.single().lifeCount).isEqualTo(30)
        assertThat(samples).isEmpty()
    }

    @Test
    fun aClinicalRecordReachesTheDataWatcher() {
        val gatt = startDriver(state = null)
        // Words as in the ported Libre3BackfillTest: lifeCount, three raw channels, reserved, current, historic.
        val words = intArrayOf(1234, 0x0101, 0x0202, 0x0E03, 0, 140, 120)
        val plain = ByteArray(14) { i -> ((words[i / 2] shr (8 * (i % 2))) and 0xFF).toByte() }
        gatt.events.offer(Libre3BluetoothUuids.CLINICAL_DATA to frame(plain, Libre3PacketKind.KIND_5))
        awaitCondition("clinical record") { clinical.size == 1 }
        assertThat(clinical.single().lifeCount).isEqualTo(1234)
        assertThat(clinical.single().currentGlucoseMgdl).isEqualTo(140)
    }

    @Test
    fun aHistoricalPageReachesTheDataWatcher() {
        val gatt = startDriver(state = null)
        // Page plaintext from the ported Libre3BackfillTest.
        val plain = "8e0369006b006d006b0069006e00".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        gatt.events.offer(Libre3BluetoothUuids.HISTORIC_DATA to frame(plain, Libre3PacketKind.KIND_4))
        awaitCondition("historical page") { pages.size == 1 }
        assertThat(pages.single().startLifeCount).isEqualTo(Libre3HistoricalPage.parse(plain).startLifeCount)
        assertThat(pages.single().values).isEqualTo(Libre3HistoricalPage.parse(plain).values)
    }

    @Test
    fun withoutBackfillStateNothingIsWritten() {
        val gatt = startDriver(state = null)
        sendGlucose(gatt, lifeCount = 1000)
        awaitCondition("realtime reading") { realtime.size == 1 }
        now.addAndGet(60_000)
        Thread.sleep(300)
        assertThat(gatt.writes).isEmpty()
    }

    @Test
    fun theFirstRealtimeReadingOfASessionStartsTheBackfillOnce() {
        val state = MemoryBackfillState(newest = null, cursor = null)
        val gatt = startDriver(state)
        sendGlucose(gatt, lifeCount = 1000)
        sendGlucose(gatt, lifeCount = 1001)
        awaitCondition("two readings") { realtime.size == 2 }
        awaitCondition("first write") { patchControlWrites(gatt).isNotEmpty() }
        Thread.sleep(200)
        val writes = patchControlWrites(gatt)
        assertThat(writes).hasSize(1)
        val (plaintext, sequence) = commandOf(writes.single().second)
        assertThat(sequence).isEqualTo(1)
        assertThat(plaintext.toList()).isEqualTo(Libre3PatchControlCommand.historicalBackfillFrom(990).plaintext.toList())
        assertThat(state.saved).containsExactly(Libre3BackfillCursor(990, 10))
    }

    @Test
    fun theBackfillIsPlannedBeforeTheNewReadingIsStored() {
        val state = MemoryBackfillState(newest = 900, cursor = Libre3BackfillCursor(850, 10))
        val gatt = startDriver(state) { lifeCount -> state.newest = lifeCount }
        sendGlucose(gatt, lifeCount = 1000)
        awaitCondition("first write") { patchControlWrites(gatt).isNotEmpty() }
        val (plaintext, _) = commandOf(patchControlWrites(gatt).first().second)
        assertThat(plaintext.toList()).isEqualTo(Libre3PatchControlCommand.historicalBackfillFrom(890).plaintext.toList())
    }

    @Test
    fun theBackfillCommandsFollowTheSequencerAndNeverShutTheSensorDown() {
        val state = MemoryBackfillState(newest = 900, cursor = Libre3BackfillCursor(850, 10))
        val gatt = startDriver(state)
        sendGlucose(gatt, lifeCount = 1000)
        awaitCondition("first write") { patchControlWrites(gatt).size == 1 }
        // No historic answer: the step ends after 8 s of the fake clock (HISTORICAL timing).
        now.addAndGet(8_000)
        awaitCondition("second write") { patchControlWrites(gatt).size == 2 }
        now.addAndGet(8_000)
        awaitCondition("third write") { patchControlWrites(gatt).size == 3 }
        now.addAndGet(60_000)
        Thread.sleep(300)
        val commands = patchControlWrites(gatt).map { commandOf(it.second) }
        assertThat(commands.map { it.second }).containsExactly(1, 2, 3).inOrder()
        assertThat(commands.map { it.first.toList() }).containsExactly(
            Libre3PatchControlCommand.historicalBackfillFrom(890).plaintext.toList(),
            Libre3PatchControlCommand.clinicalBackfillFrom(890).plaintext.toList(),
            Libre3PatchControlCommand.historicalBackfillFrom(840).plaintext.toList(),
        ).inOrder()
        assertThat(commands.map { it.first[0].toInt() }).doesNotContain(0x05)
        assertThat(gatt.writes.map { it.first }.toSet()).containsExactly(Libre3BluetoothUuids.PATCH_CONTROL)
    }

    @Test
    fun aFailedWriteEndsTheBackfillButNotTheSession() {
        val state = MemoryBackfillState(newest = 900, cursor = Libre3BackfillCursor(850, 10))
        val gatt = startDriver(state)
        gatt.failWrites = true
        sendGlucose(gatt, lifeCount = 1000)
        awaitCondition("first write") { patchControlWrites(gatt).size == 1 }
        now.addAndGet(30_000)
        Thread.sleep(300)
        assertThat(patchControlWrites(gatt)).hasSize(1)
        assertThat(driver!!.isSessionUp()).isTrue()
        sendGlucose(gatt, lifeCount = 1001)
        awaitCondition("reading after the failed write") { realtime.size == 2 }
    }

    @Test
    fun theWatchdogDropsASilentLinkAndTheDriverReconnects() {
        val gatt = startDriver(state = null)
        now.addAndGet(Libre3NoDataWatchdog.LIMIT_MS)
        awaitSession(up = false, reason = Libre3DisconnectPolicy.Reason.LINK_LOST.name)
        assertThat(gatt.disconnects.get()).isAtLeast(1)
        assertThat(gatt.writes).isEmpty()
        awaitSession(up = true)
        assertThat(gatts.size).isAtLeast(2)
    }

    @Test
    fun aMessageKeepsTheWatchdogQuiet() {
        val gatt = startDriver(state = null)
        now.addAndGet(Libre3NoDataWatchdog.LIMIT_MS - 60_000)
        sendGlucose(gatt, lifeCount = 30)
        awaitCondition("realtime reading") { realtime.size == 1 }
        now.addAndGet(Libre3NoDataWatchdog.LIMIT_MS - 60_000)
        Thread.sleep(400)
        assertThat(gatt.disconnects.get()).isEqualTo(0)
        assertThat(driver!!.isSessionUp()).isTrue()
    }

    // WP24c (D72): DEBUG lines for the backfill. Written by the lead; read-only for the worker.
    private fun withDebugLines(block: (List<String>) -> Unit) {
        val lines = CopyOnWriteArrayList<String>()
        val oldSink = Libre3Log.sink
        val oldLevel = Libre3Log.minLevel
        Libre3Log.sink = Libre3LogSink { level, message, _ -> if (level == Libre3LogLevel.DEBUG) lines.add(message) }
        Libre3Log.minLevel = Libre3LogLevel.DEBUG
        try {
            block(lines)
        } finally {
            Libre3Log.sink = oldSink
            Libre3Log.minLevel = oldLevel
        }
    }

    @Test
    fun theBackfillPlanIsLoggedAtDebug() = withDebugLines { lines ->
        val state = MemoryBackfillState(newest = null, cursor = null)
        val gatt = startDriver(state)
        sendGlucose(gatt, lifeCount = 1000)
        val expected = Libre3BackfillLog.plan(1000, null, null, Libre3BackfillCursor(990, 10))
        awaitCondition("plan line") { lines.any { it.endsWith(expected) } }
    }

    @Test
    fun aHistoricalPageIsLoggedAtDebug() = withDebugLines { lines ->
        val gatt = startDriver(state = null)
        val plain = "8e0369006b006d006b0069006e00".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        gatt.events.offer(Libre3BluetoothUuids.HISTORIC_DATA to frame(plain, Libre3PacketKind.KIND_4))
        val expected = Libre3BackfillLog.page(Libre3HistoricalPage.parse(plain))
        awaitCondition("page line") { lines.any { it.endsWith(expected) } }
    }

    @Test
    fun aClinicalRecordIsLoggedAtDebug() = withDebugLines { lines ->
        val gatt = startDriver(state = null)
        val words = intArrayOf(1234, 0x0101, 0x0202, 0x0E03, 0, 140, 120)
        val plain = ByteArray(14) { i -> ((words[i / 2] shr (8 * (i % 2))) and 0xFF).toByte() }
        gatt.events.offer(Libre3BluetoothUuids.CLINICAL_DATA to frame(plain, Libre3PacketKind.KIND_5))
        val expected = Libre3BackfillLog.clinical(Libre3ClinicalRecord.parse(plain))
        awaitCondition("clinical line") { lines.any { it.endsWith(expected) } }
    }
}
