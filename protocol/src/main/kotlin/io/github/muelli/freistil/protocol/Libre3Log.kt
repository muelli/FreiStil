// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/commonMain/kotlin/app/aaps/plugins/libre3/Libre3Log.kt (expect fun replaced by a sink; TRACE and DEBUG added).
package io.github.muelli.freistil.protocol

/** Log severity, ordered from least to most severe. */
enum class Libre3LogLevel { TRACE, DEBUG, INFO, WARN, ERROR }

/**
 * Receives log lines from [Libre3Log]. The app installs a real sink;
 * the default [NONE] discards everything.
 */
fun interface Libre3LogSink {
    fun write(level: Libre3LogLevel, message: String, cause: Throwable?)

    companion object {
        /** Discards every line. */
        val NONE: Libre3LogSink = Libre3LogSink { _, _, _ -> }
    }
}

/**
 * Logging facade for the protocol module.
 *
 * The app installs the sink (Android: rolling file plus logcat). Trace lines may carry
 * lengths, opcodes, sequence numbers and timings, never key bytes, the BLE PIN, or a
 * full serial or Bluetooth address (use `Libre3LogMask`).
 *
 * Logging never throws: exceptions from message builders or the sink are dropped.
 */
object Libre3Log {
    @Volatile
    var sink: Libre3LogSink = Libre3LogSink.NONE

    @Volatile
    var minLevel: Libre3LogLevel = Libre3LogLevel.INFO

    fun isEnabled(level: Libre3LogLevel): Boolean = level >= minLevel

    fun t(message: () -> String) = emit(Libre3LogLevel.TRACE, null, message)

    fun d(message: () -> String) = emit(Libre3LogLevel.DEBUG, null, message)

    fun i(message: String) = emit(Libre3LogLevel.INFO, null) { message }

    fun w(message: String) = emit(Libre3LogLevel.WARN, null) { message }

    fun e(message: String) = emit(Libre3LogLevel.ERROR, null) { message }

    fun e(message: String, cause: Throwable) = emit(Libre3LogLevel.ERROR, cause) { message }

    private inline fun emit(level: Libre3LogLevel, cause: Throwable?, message: () -> String) {
        if (!isEnabled(level)) return
        try {
            sink.write(level, message(), cause)
        } catch (ignored: Exception) {
            // Logging must never break the caller.
        }
    }
}
