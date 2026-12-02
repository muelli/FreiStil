// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12f, rule 3). Read-only for the implementing worker.
// D23: the Android sink writes a rolling file in app storage (two files, each about 1 MB at most)
// and logcat. It never throws. The level comes from the settings at app start.
package io.github.muelli.freistil.log

import android.util.Log
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.settings.Libre3Settings
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3AndroidLogSinkTest {

    @get:Rule
    val temp = TemporaryFolder()

    private companion object {
        // 2027-01-15 12:00:00.250 UTC.
        const val NOW = 1_800_014_400_250L
    }

    private fun sink(dir: File = temp.root, maxBytes: Long = Libre3AndroidLogSink.MAX_FILE_BYTES) =
        Libre3AndroidLogSink(dir, maxBytes, clock = { NOW })

    @Test
    fun theLimitsAreTheAgreedOnes() {
        assertThat(Libre3AndroidLogSink.MAX_FILE_BYTES).isEqualTo(1_000_000L)
        assertThat(Libre3AndroidLogSink.FILE_NAME).isEqualTo("freistil.log")
        assertThat(Libre3AndroidLogSink.OLD_FILE_NAME).isEqualTo("freistil.log.1")
        assertThat(Libre3AndroidLogSink.TAG).isEqualTo("FreiStil")
    }

    @Test
    fun aLineHasTimeLevelAndMessage() {
        sink().write(Libre3LogLevel.INFO, "NFC: reader on", null)
        assertThat(File(temp.root, "freistil.log").readText())
            .isEqualTo("2027-01-15T12:00:00.250Z INFO NFC: reader on\n")
    }

    @Test
    fun aCauseAddsItsClassAndMessage() {
        sink().write(Libre3LogLevel.ERROR, "scan failed", IllegalStateException("tag lost"))
        assertThat(File(temp.root, "freistil.log").readText())
            .isEqualTo("2027-01-15T12:00:00.250Z ERROR scan failed (IllegalStateException: tag lost)\n")
    }

    @Test
    fun theFolderIsMadeWhenItIsMissing() {
        val dir = File(temp.root, "logs")
        sink(dir).write(Libre3LogLevel.WARN, "x", null)
        assertThat(File(dir, "freistil.log").exists()).isTrue()
    }

    @Test
    fun aFullFileBecomesTheOldFileAndOnlyTwoFilesStay() {
        val s = sink(maxBytes = 100)
        repeat(30) { s.write(Libre3LogLevel.INFO, "line number $it", null) }
        val names = temp.root.list()!!.sorted()
        assertThat(names).containsExactly("freistil.log", "freistil.log.1")
        assertThat(File(temp.root, "freistil.log").length()).isAtMost(200L)
        assertThat(File(temp.root, "freistil.log").readText()).contains("line number 29")
    }

    @Test
    fun filesListsTheOldFileFirst() {
        val s = sink(maxBytes = 100)
        assertThat(s.files()).isEmpty()
        repeat(30) { s.write(Libre3LogLevel.INFO, "line number $it", null) }
        assertThat(s.files().map { it.name }).containsExactly("freistil.log.1", "freistil.log").inOrder()
    }

    @Test
    fun everyLineAlsoGoesToLogcatWithTheMatchingPriority() {
        ShadowLog.clear()
        val s = sink()
        s.write(Libre3LogLevel.TRACE, "t", null)
        s.write(Libre3LogLevel.DEBUG, "d", null)
        s.write(Libre3LogLevel.INFO, "i", null)
        s.write(Libre3LogLevel.WARN, "w", null)
        s.write(Libre3LogLevel.ERROR, "e", null)
        val logs = ShadowLog.getLogsForTag("FreiStil")
        assertThat(logs.map { it.type }).containsExactly(Log.VERBOSE, Log.DEBUG, Log.INFO, Log.WARN, Log.ERROR).inOrder()
        assertThat(logs.map { it.msg }).containsExactly("t", "d", "i", "w", "e").inOrder()
    }

    @Test
    fun aFolderThatCannotBeWrittenDoesNotThrow() {
        val blocker = temp.newFile("blocker")
        sink(File(blocker, "logs")).write(Libre3LogLevel.ERROR, "x", null)
    }

    @Test
    fun theAppStartInstallsTheSinkAndTheLevelFromTheSettings() {
        val app = RuntimeEnvironment.getApplication()
        assertThat(Libre3Log.sink).isInstanceOf(Libre3AndroidLogSink::class.java)
        assertThat(Libre3Log.minLevel).isEqualTo(Libre3Settings(app).logLevel)
    }

    @Test
    fun theAppSinkWritesIntoTheLogsFolderOfTheAppStorage() {
        val app = RuntimeEnvironment.getApplication()
        assertThat(Libre3AndroidLogSink.folder(app)).isEqualTo(File(app.filesDir, "logs"))
    }
}
