// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19a, rule 3). Read-only for the implementing worker.
// D57: the real client writes BloodGlucoseRecord of connect-client 1.1.0: interstitial fluid,
// automatically recorded, client record ID and version from the mirror, the zone offset kept.
// Calls into Health Connect itself are checked on a phone in WP14.
package io.github.muelli.freistil.health

import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3HealthConnectClientTest {

    private val input = Libre3HealthRecord("freistil-3RRC989AQQ-1234", 3L, 1_800_000_000_000L, 3600, 131.0)

    @Test
    fun aRecordBecomesABloodGlucoseRecord() {
        val record = Libre3HealthConnectClient.toRecord(input)
        assertThat(record.time).isEqualTo(Instant.ofEpochMilli(1_800_000_000_000L))
        assertThat(record.zoneOffset).isEqualTo(ZoneOffset.ofTotalSeconds(3600))
        assertThat(record.level.inMilligramsPerDeciliter).isWithin(1e-9).of(131.0)
        assertThat(record.specimenSource).isEqualTo(BloodGlucoseRecord.SPECIMEN_SOURCE_INTERSTITIAL_FLUID)
        assertThat(record.mealType).isEqualTo(MealType.MEAL_TYPE_UNKNOWN)
        assertThat(record.relationToMeal).isEqualTo(BloodGlucoseRecord.RELATION_TO_MEAL_UNKNOWN)
    }

    @Test
    fun theMetadataCarriesIdVersionAndMethod() {
        val metadata = Libre3HealthConnectClient.toRecord(input).metadata
        assertThat(metadata.clientRecordId).isEqualTo("freistil-3RRC989AQQ-1234")
        assertThat(metadata.clientRecordVersion).isEqualTo(3L)
        assertThat(metadata.recordingMethod).isEqualTo(Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED)
        assertThat(metadata.device!!.type).isEqualTo(Device.TYPE_UNKNOWN)
    }
}
