// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29c1, rule 3). Read-only for the implementing worker.
// The alarm state survives a restart of the process, and the inputs come from the store.
package io.github.muelli.freistil.alarm

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import io.github.muelli.freistil.store.readings.Libre3ReadingsReader
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3AlarmAndroidPartsTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val minute = 60_000L
    private val start = 1_800_000_000_000L

    @Test
    fun aNewInstallHasAnEmptyState() {
        assertThat(Libre3AlarmPrefsStore(context).load()).isEqualTo(Libre3AlarmState())
    }

    @Test
    fun aSavedStateReadsBackInANewStore() {
        val state = Libre3AlarmState(Libre3AlarmKind.URGENT_LOW, 123L, Libre3AlarmKind.URGENT_LOW, 456L)
        Libre3AlarmPrefsStore(context).save(state)
        assertThat(Libre3AlarmPrefsStore(context).load()).isEqualTo(state)
        Libre3AlarmPrefsStore(context).save(Libre3AlarmState())
        assertThat(Libre3AlarmPrefsStore(context).load()).isEqualTo(Libre3AlarmState())
    }

    private fun reader(newest: Libre3DisplayReading?) = object : Libre3ReadingsReader {
        override fun newest() = newest
        override fun since(fromMs: Long) = emptyList<Libre3DisplayReading>()
        override fun between(fromMs: Long, toMs: Long) = emptyList<Libre3DisplayReading>()
        override fun oldestTimestampMs(): Long? = null
    }

    @Test
    fun theInputsComeFromTheStoreAndTheSensor() {
        val inputs = Libre3AlarmStoreInputs(
            reader = reader(Libre3DisplayReading(start + 90 * minute, 65, null)),
            sensor = { Libre3AlarmSensor(activatedAtMs = start, warmupMinutes = 60, wearMinutes = 21600) },
        )
        val input = inputs.read(start + 91 * minute)
        assertThat(input).isEqualTo(
            Libre3AlarmInput(start + 91 * minute, start + 60 * minute, start + 90 * minute, 65),
        )
    }

    @Test
    fun withoutAStoredSensorNothingRuns() {
        val inputs = Libre3AlarmStoreInputs(reader(null), sensor = { null })
        assertThat(inputs.read(start).sensorActiveSinceMs).isNull()
    }
}
