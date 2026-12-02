// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.export

import java.io.File
import java.io.FileNotFoundException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Joins the log files into one text file. The bytes of each file stay unchanged. */
object Libre3LogExport {

    /** Copies each existing file in the given order. Does not close [out]. */
    fun write(files: List<File>, out: OutputStream) {
        for (file in files) {
            // A file can vanish before the copy. Such a file is skipped.
            val input = try {
                file.inputStream()
            } catch (e: FileNotFoundException) {
                continue
            }
            input.use { it.copyTo(out) }
        }
        out.flush()
    }

    /** Gives the file name for the day of [nowMs] in [zone]. */
    fun fileName(nowMs: Long, zone: TimeZone): String {
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = zone }
        return "freistil-log-" + day.format(Date(nowMs)) + ".txt"
    }
}
