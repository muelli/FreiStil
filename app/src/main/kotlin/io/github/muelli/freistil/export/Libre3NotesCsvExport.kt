// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.export

import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import java.io.Writer
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Writes the stored notes as CSV (RFC 4180). Numbers use a point, never the phone locale. */
object Libre3NotesCsvExport {

    const val HEADER = "time_utc,time_local,kind,amount,unit,text"

    /** Writes the header and one line per note, oldest first. Does not close [out]. */
    fun write(notes: List<Libre3Note>, out: Writer, zone: TimeZone) {
        val utc = formatter("yyyy-MM-dd'T'HH:mm:ss'Z'", TimeZone.getTimeZone("UTC"))
        val local = formatter("yyyy-MM-dd HH:mm:ss", zone)
        out.write(HEADER + "\n")
        for (note in notes.sortedBy { it.timestampMs }) {
            val fields = listOf(
                utc.format(Date(note.timestampMs)),
                local.format(Date(note.timestampMs)),
                note.kind.name.lowercase(Locale.ROOT),
                note.amount?.let { BigDecimal(it.toString()).stripTrailingZeros().toPlainString() }.orEmpty(),
                if (note.amount == null) "" else unitOf(note.kind),
                note.text,
            )
            out.write(fields.joinToString(",") { quote(it) } + "\n")
        }
        out.flush()
    }

    /** Gives the file name for the day of [nowMs] in [zone]. */
    fun fileName(nowMs: Long, zone: TimeZone): String =
        "freistil-notes-" + formatter("yyyy-MM-dd", zone).format(Date(nowMs)) + ".csv"

    // The unit of the amount. Empty for a kind without an amount.
    private fun unitOf(kind: Libre3NoteKind): String = when (kind) {
        Libre3NoteKind.FOOD -> "g"
        Libre3NoteKind.RAPID_INSULIN, Libre3NoteKind.LONG_INSULIN -> "U"
        Libre3NoteKind.EXERCISE -> "min"
        Libre3NoteKind.NOTE -> ""
    }

    private fun formatter(pattern: String, zone: TimeZone) =
        SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = zone }

    // Only special fields are quoted.
    private fun quote(field: String): String =
        if (field.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }
}
