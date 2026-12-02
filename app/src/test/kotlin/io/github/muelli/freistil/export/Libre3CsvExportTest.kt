// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP16a, rule 3). Read-only for the implementing worker.
// D21: the CSV has a header and one line per stored row. Numbers use a point, empty fields mean no
// value, time is given in UTC and in the phone time zone. Fields with a comma or quote are quoted.
package io.github.muelli.freistil.export

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.store.readings.Libre3StoredReading
import java.io.StringWriter
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Test

class Libre3CsvExportTest {

    private companion object {
        // 2027-01-15 12:00:00 UTC.
        const val NOW = 1_800_014_400_000L
        val BERLIN: TimeZone = TimeZone.getTimeZone("Europe/Berlin")
    }

    private var saved: Locale? = null

    @Before
    fun germanLocale() {
        // The export must not use the decimal comma of the phone locale.
        saved = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
    }

    @After
    fun restoreLocale() = Locale.setDefault(saved!!)

    private fun csv(vararg rows: Libre3StoredReading): List<String> {
        val out = StringWriter()
        Libre3CsvExport.write(rows.toList(), out, BERLIN)
        return out.toString().split("\n")
    }

    @Test
    fun theHeaderNamesTheColumns() {
        assertThat(Libre3CsvExport.HEADER).isEqualTo(
            "time_utc,time_local,glucose_mgdl,glucose_mmol,trend,rate_mgdl_per_min,source,usable," +
                "sensor_serial,sensor_minute,raw_value",
        )
    }

    @Test
    fun noRowsGiveTheHeaderOnly() {
        assertThat(csv()).containsExactly(Libre3CsvExport.HEADER, "").inOrder()
    }

    @Test
    fun aFullRowHasEveryField() {
        val lines = csv(Libre3StoredReading("3RRC989AQQ", 4321, NOW, 123, 1050, "REALTIME", "Flat", 0.5, true))
        assertThat(lines[1]).isEqualTo(
            "2027-01-15T12:00:00Z,2027-01-15 13:00:00,123,6.8,Flat,0.50,REALTIME,true,3RRC989AQQ,4321,1050",
        )
    }

    @Test
    fun missingValuesAreEmptyFields() {
        val lines = csv(Libre3StoredReading("3RRC989AQQ", 10, NOW, null, 0, "HISTORICAL", null, null, false))
        assertThat(lines[1]).isEqualTo("2027-01-15T12:00:00Z,2027-01-15 13:00:00,,,,,HISTORICAL,false,3RRC989AQQ,10,0")
    }

    @Test
    fun aNegativeRateKeepsItsSignAndTwoDecimals() {
        val lines = csv(Libre3StoredReading("S", 1, NOW, 100, 1, "CLINICAL", null, -1.256, true))
        assertThat(lines[1].split(",")[5]).isEqualTo("-1.26")
    }

    @Test
    fun rowsKeepTheirOrderAndEndWithANewline() {
        val lines = csv(
            Libre3StoredReading("S", 1, NOW, 100, 1, "REALTIME", null, null, true),
            Libre3StoredReading("S", 2, NOW + 60_000L, 101, 1, "REALTIME", null, null, true),
        )
        assertThat(lines).hasSize(4)
        assertThat(lines[1]).contains(",100,")
        assertThat(lines[2]).startsWith("2027-01-15T12:01:00Z,")
        assertThat(lines[3]).isEmpty()
    }

    @Test
    fun aFieldWithACommaOrAQuoteIsQuoted() {
        val lines = csv(Libre3StoredReading("S", 1, NOW, 100, 1, "REALTIME", "a,\"b\"", null, true))
        assertThat(lines[1].split(",", limit = 5)[4]).startsWith("\"a,\"\"b\"\"\",")
    }

    @Test
    fun theFileNameCarriesTheLocalDate() {
        assertThat(Libre3CsvExport.fileName(NOW, BERLIN)).isEqualTo("freistil-readings-2027-01-15.csv")
        // 23:30 UTC is already the next day in Berlin.
        val late = NOW + 11 * 3_600_000L + 30 * 60_000L
        assertThat(Libre3CsvExport.fileName(late, BERLIN)).isEqualTo("freistil-readings-2027-01-16.csv")
    }
}
