// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP-L, rule 3). Read-only for the implementing worker.
package io.github.muelli.freistil.protocol

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class Libre3LogTest {

    private data class Line(val level: Libre3LogLevel, val message: String, val cause: Throwable?)

    private val lines = mutableListOf<Line>()

    @BeforeEach
    fun captureLines() {
        Libre3Log.sink = Libre3LogSink { level, message, cause -> lines.add(Line(level, message, cause)) }
        Libre3Log.minLevel = Libre3LogLevel.INFO
    }

    @AfterEach
    fun restoreDefaults() {
        Libre3Log.sink = Libre3LogSink.NONE
        Libre3Log.minLevel = Libre3LogLevel.INFO
    }

    @Test
    fun levelsAreOrderedFromTraceToError() {
        assertThat(Libre3LogLevel.entries.map { it.name })
            .containsExactly("TRACE", "DEBUG", "INFO", "WARN", "ERROR").inOrder()
    }

    @Test
    fun defaultMinimumLevelIsInfo() {
        Libre3Log.minLevel = Libre3LogLevel.INFO
        assertThat(Libre3Log.isEnabled(Libre3LogLevel.TRACE)).isFalse()
        assertThat(Libre3Log.isEnabled(Libre3LogLevel.DEBUG)).isFalse()
        assertThat(Libre3Log.isEnabled(Libre3LogLevel.INFO)).isTrue()
        assertThat(Libre3Log.isEnabled(Libre3LogLevel.ERROR)).isTrue()
    }

    @Test
    fun traceAndDebugMessagesAreNotBuiltWhenTheirLevelIsOff() {
        var built = 0
        Libre3Log.t { built++; "trace" }
        Libre3Log.d { built++; "debug" }
        assertThat(built).isEqualTo(0)
        assertThat(lines).isEmpty()
    }

    @Test
    fun traceIsWrittenWhenTheMinimumLevelIsTrace() {
        Libre3Log.minLevel = Libre3LogLevel.TRACE
        Libre3Log.t { "write 18 bytes to 089822CE" }
        Libre3Log.d { "state CONNECTED" }
        assertThat(lines).containsExactly(
            Line(Libre3LogLevel.TRACE, "write 18 bytes to 089822CE", null),
            Line(Libre3LogLevel.DEBUG, "state CONNECTED", null),
        ).inOrder()
    }

    @Test
    fun infoWarnAndErrorKeepTheBaseSignatures() {
        val cause = IllegalStateException("boom")
        Libre3Log.i("info")
        Libre3Log.w("warn")
        Libre3Log.e("error")
        Libre3Log.e("error with cause", cause)
        assertThat(lines).containsExactly(
            Line(Libre3LogLevel.INFO, "info", null),
            Line(Libre3LogLevel.WARN, "warn", null),
            Line(Libre3LogLevel.ERROR, "error", null),
            Line(Libre3LogLevel.ERROR, "error with cause", cause),
        ).inOrder()
    }

    @Test
    fun linesBelowTheMinimumLevelAreDropped() {
        Libre3Log.minLevel = Libre3LogLevel.WARN
        Libre3Log.i("dropped")
        Libre3Log.w("kept")
        assertThat(lines.map { it.message }).containsExactly("kept")
    }

    @Test
    fun aFailingSinkNeverReachesTheCaller() {
        Libre3Log.sink = Libre3LogSink { _, _, _ -> throw IllegalStateException("disk full") }
        Libre3Log.minLevel = Libre3LogLevel.TRACE
        Libre3Log.t { "trace" }
        Libre3Log.i("info")
        Libre3Log.e("error", RuntimeException("x"))
        // Reaching this line is the assertion: logging must never break a session.
    }

    @Test
    fun aFailingMessageBuilderNeverReachesTheCaller() {
        Libre3Log.minLevel = Libre3LogLevel.TRACE
        Libre3Log.t { error("bad message builder") }
        assertThat(lines).isEmpty()
    }

    @Test
    fun theNoneSinkDiscardsEverything() {
        Libre3Log.sink = Libre3LogSink.NONE
        Libre3Log.minLevel = Libre3LogLevel.TRACE
        Libre3Log.t { "trace" }
        Libre3Log.e("error")
        assertThat(lines).isEmpty()
    }
}
