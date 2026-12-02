// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP16a, rule 3). Read-only for the implementing worker.
// D23: the log export joins the log files, oldest first, into one text file. Bytes stay unchanged.
package io.github.muelli.freistil.export

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Libre3LogExportTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun file(name: String, text: String) = File(temp.root, name).apply { writeText(text) }

    @Test
    fun theFilesAreJoinedInTheGivenOrder() {
        val out = ByteArrayOutputStream()
        Libre3LogExport.write(listOf(file("freistil.log.1", "old 1\nold 2\n"), file("freistil.log", "new\n")), out)
        assertThat(out.toString(Charsets.UTF_8)).isEqualTo("old 1\nold 2\nnew\n")
    }

    @Test
    fun noFilesGiveAnEmptyExport() {
        val out = ByteArrayOutputStream()
        Libre3LogExport.write(emptyList(), out)
        assertThat(out.size()).isEqualTo(0)
    }

    @Test
    fun aFileThatVanishedIsSkipped() {
        val out = ByteArrayOutputStream()
        Libre3LogExport.write(listOf(File(temp.root, "gone.log"), file("freistil.log", "line\n")), out)
        assertThat(out.toString(Charsets.UTF_8)).isEqualTo("line\n")
    }

    @Test
    fun theFileNameCarriesTheLocalDate() {
        assertThat(Libre3LogExport.fileName(1_800_014_400_000L, TimeZone.getTimeZone("UTC")))
            .isEqualTo("freistil-log-2027-01-15.txt")
    }
}
