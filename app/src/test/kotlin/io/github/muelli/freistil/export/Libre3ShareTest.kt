// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP24b, rule 3). Read-only for the implementing worker.
// D72: the share sheet gets a content URI from the FileProvider; old share files are removed.
package io.github.muelli.freistil.export

import android.content.Intent
import android.net.Uri
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3ShareTest {

    private val app get() = RuntimeEnvironment.getApplication()

    @Before
    fun resetFileProvider() = FileProviderReset.reset()

    @Suppress("DEPRECATION")
    private fun inner(chooser: Intent): Intent = chooser.getParcelableExtra(Intent.EXTRA_INTENT)!!

    @Suppress("DEPRECATION")
    private fun stream(send: Intent): Uri = send.getParcelableExtra(Intent.EXTRA_STREAM)!!

    @Test
    fun theAuthorityIsThePackageNameWithShare() {
        assertThat(Libre3Share.authority(app)).isEqualTo(app.packageName + ".share")
    }

    @Test
    fun aShareFileLivesInTheCacheShareFolder() {
        val file = Libre3Share.file(app, "freistil-log-2027-01-15.txt")
        assertThat(file).isEqualTo(File(File(app.cacheDir, Libre3Share.FOLDER), "freistil-log-2027-01-15.txt"))
        assertThat(file.parentFile!!.isDirectory).isTrue()
    }

    @Test
    fun aNewShareRemovesTheFilesOfEarlierShares() {
        Libre3Share.file(app, "old.txt").writeText("old")
        val file = Libre3Share.file(app, "new.txt")
        assertThat(file.parentFile!!.list()!!.toList()).doesNotContain("old.txt")
    }

    @Test
    fun theIntentIsAChooserAroundSend() {
        val file = Libre3Share.file(app, "freistil-log-2027-01-15.txt").apply { writeText("line\n") }
        val chooser = Libre3Share.intent(app, file, "text/plain")
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        val send = inner(chooser)
        assertThat(send.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(send.type).isEqualTo("text/plain")
        assertThat(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun theStreamIsAContentUriOfTheShareProvider() {
        val file = Libre3Share.file(app, "freistil-readings-2027-01-15.csv").apply { writeText("a,b\n") }
        val send = inner(Libre3Share.intent(app, file, "text/csv"))
        val uri = stream(send)
        assertThat(uri.scheme).isEqualTo("content")
        assertThat(uri.authority).isEqualTo(Libre3Share.authority(app))
        assertThat(uri.lastPathSegment).isEqualTo("freistil-readings-2027-01-15.csv")
        // The chooser passes the grant on only through ClipData.
        assertThat(send.clipData!!.getItemAt(0).uri).isEqualTo(uri)
    }

    @Test
    fun theUriGivesTheFileContent() {
        val file = Libre3Share.file(app, "freistil-log-2027-01-15.txt").apply { writeText("first\nsecond\n") }
        val uri = stream(inner(Libre3Share.intent(app, file, "text/plain")))
        val text = app.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        assertThat(text).isEqualTo("first\nsecond\n")
    }
}
