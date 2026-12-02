// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19a, rule 3). Read-only for the implementing worker.
// D57: one record per sensor minute. The ID is made of serial and minute. The version is the
// source rank of the store (historical 1, clinical 2, realtime 3), so Health Connect keeps the
// same reading for a minute as the store. Rows that are not usable, or have no value, give none.
package io.github.muelli.freistil.health

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.readings.Libre3StoredReading
import java.time.Instant
import java.time.ZoneId
import org.junit.Test

class Libre3HealthRecordMapperTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val summer = Instant.parse("2026-07-01T12:00:00Z").toEpochMilli()
    private val winter = Instant.parse("2026-01-15T12:00:00Z").toEpochMilli()

    private fun row(source: String, mgdl: Int? = 140, usable: Boolean = true, timeMs: Long = summer) =
        Libre3StoredReading("3RRC989AQQ", 1234, timeMs, mgdl, 1400, source, null, null, usable)

    @Test
    fun aUsableRealtimeRowGivesARecordWithVersionThree() {
        assertThat(Libre3HealthRecordMapper.map(row("REALTIME"), berlin))
            .isEqualTo(Libre3HealthRecord("freistil-3RRC989AQQ-1234", 3L, summer, 7200, 140.0))
    }

    @Test
    fun clinicalIsVersionTwoAndHistoricalIsVersionOne() {
        assertThat(Libre3HealthRecordMapper.map(row("CLINICAL"), berlin)!!.version).isEqualTo(2L)
        assertThat(Libre3HealthRecordMapper.map(row("HISTORICAL"), berlin)!!.version).isEqualTo(1L)
    }

    @Test
    fun theZoneOffsetIsTheOneAtTheTimeOfTheReading() {
        assertThat(Libre3HealthRecordMapper.map(row("REALTIME", timeMs = winter), berlin)!!.zoneOffsetSeconds)
            .isEqualTo(3600)
    }

    @Test
    fun aRowThatIsNotUsableGivesNoRecord() {
        assertThat(Libre3HealthRecordMapper.map(row("REALTIME", usable = false), berlin)).isNull()
    }

    @Test
    fun aRowWithoutAValueGivesNoRecord() {
        assertThat(Libre3HealthRecordMapper.map(row("HISTORICAL", mgdl = null), berlin)).isNull()
    }

    @Test
    fun theIdDependsOnlyOnSerialAndMinute() {
        assertThat(Libre3HealthRecordMapper.clientRecordId("3RRC989AQQ", 1234)).isEqualTo("freistil-3RRC989AQQ-1234")
        assertThat(Libre3HealthRecordMapper.map(row("HISTORICAL"), berlin)!!.clientRecordId)
            .isEqualTo(Libre3HealthRecordMapper.map(row("REALTIME"), berlin)!!.clientRecordId)
    }
}
