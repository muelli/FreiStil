// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.export

import io.github.muelli.freistil.store.readings.Libre3StoredReading
import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Writes the stored readings as CSV (RFC 4180). Numbers use a point, never the phone locale. */
object Libre3CsvExport {

    const val HEADER = "time_utc,time_local,glucose_mgdl,glucose_mmol,trend,rate_mgdl_per_min,source,usable," +
        "sensor_serial,sensor_minute,raw_value"

    /** Writes the header and one line per row. Does not close [out]. */
    fun write(rows: List<Libre3StoredReading>, out: Writer, zone: TimeZone) {
        val utc = formatter("yyyy-MM-dd'T'HH:mm:ss'Z'", TimeZone.getTimeZone("UTC"))
        val local = formatter("yyyy-MM-dd HH:mm:ss", zone)
        out.write(HEADER + "\n")
        for (row in rows) {
            val fields = listOf(
                utc.format(Date(row.timestampMs)),
                local.format(Date(row.timestampMs)),
                row.glucoseMgdl?.toString().orEmpty(),
                row.glucoseMgdl?.let { Libre3GlucoseFormat.format(it, Libre3GlucoseUnit.MMOL, Locale.ROOT) }.orEmpty(),
                row.trend.orEmpty(),
                row.rateOfChangeMgdlPerMin?.let { String.format(Locale.ROOT, "%.2f", it) }.orEmpty(),
                row.source,
                row.usable.toString(),
                row.serial,
                row.lifeCount.toString(),
                row.rawValue.toString(),
            )
            out.write(fields.joinToString(",") { quote(it) } + "\n")
        }
        out.flush()
    }

    /** Gives the file name for the day of [nowMs] in [zone]. */
    fun fileName(nowMs: Long, zone: TimeZone): String =
        "freistil-readings-" + formatter("yyyy-MM-dd", zone).format(Date(nowMs)) + ".csv"

    private fun formatter(pattern: String, zone: TimeZone) =
        SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = zone }

    // Only fields with a comma, quote, CR or LF need quotes. Inner quotes are doubled.
    private fun quote(field: String): String =
        if (field.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }
}
