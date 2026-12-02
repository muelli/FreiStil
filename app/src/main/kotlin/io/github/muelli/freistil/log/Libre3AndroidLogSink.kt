// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.log

import android.content.Context
import android.util.Log
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.protocol.Libre3LogSink
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Writes log lines to a rolling file in app storage and to logcat.
 *
 * Two files are kept, so the log stays small. When the current file is full,
 * it becomes the old file and a new file starts.
 *
 * The facade never puts key bytes, PINs or full serials in a message (D23).
 * So the sink writes the message as it is.
 */
class Libre3AndroidLogSink(
    private val dir: File,
    private val maxBytes: Long = MAX_FILE_BYTES,
    private val clock: () -> Long = System::currentTimeMillis,
) : Libre3LogSink {

    @Synchronized
    override fun write(level: Libre3LogLevel, message: String, cause: Throwable?) {
        try {
            val priority = when (level) {
                Libre3LogLevel.TRACE -> Log.VERBOSE
                Libre3LogLevel.DEBUG -> Log.DEBUG
                Libre3LogLevel.INFO -> Log.INFO
                Libre3LogLevel.WARN -> Log.WARN
                Libre3LogLevel.ERROR -> Log.ERROR
            }
            Log.println(priority, TAG, message)
            val time = TIME.format(Instant.ofEpochMilli(clock()))
            val tail = cause?.let { " (${it.javaClass.simpleName}: ${it.message})" } ?: ""
            val bytes = "$time $level $message$tail\n".toByteArray(Charsets.UTF_8)
            if (!dir.isDirectory) dir.mkdirs()
            val file = File(dir, FILE_NAME)
            if (file.exists() && file.length() + bytes.size > maxBytes) {
                val old = File(dir, OLD_FILE_NAME)
                old.delete()
                file.renameTo(old)
            }
            file.appendBytes(bytes)
        } catch (ignored: Exception) {
            // Logging must never break the caller.
        }
    }

    /** The existing log files, the old file first. */
    fun files(): List<File> =
        listOf(File(dir, OLD_FILE_NAME), File(dir, FILE_NAME)).filter { it.exists() }

    companion object {
        const val MAX_FILE_BYTES = 1_000_000L
        const val FILE_NAME = "freistil.log"
        const val OLD_FILE_NAME = "freistil.log.1"
        const val TAG = "FreiStil"

        private val TIME: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

        fun folder(context: Context): File = File(context.filesDir, "logs")
    }
}
