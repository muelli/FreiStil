// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP22a, rule 3). Read-only for the implementing worker.
// D64: one read-only provider serves the 37 files. FreiStil checks the hashes on copy.
package io.github.muelli.freistil.keyprovider

import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3KeyProviderTest {

    private lateinit var provider: Libre3KeyProvider

    // Expected hashes from the repository manifest. The test runs in the module folder.
    private val manifest: Map<String, String> by lazy {
        val tables = File("../keymaterial-manifest/SHA256SUMS").readLines()
            .filter { it.isNotBlank() }
            .associate { line ->
                val (hash, name) = line.trim().split(Regex("\\s+"), limit = 2)
                name to hash
            }
        val scalar = File("../keymaterial-manifest/STATIC_SCALAR.sha256").readText().trim().split(Regex("\\s+"))[0]
        tables + ("static_scalar.bin" to scalar)
    }

    @Before
    fun setUp() {
        provider = Robolectric.buildContentProvider(Libre3KeyProvider::class.java)
            .create(Libre3KeyProvider.AUTHORITY).get()
    }

    private fun uri(vararg segments: String): Uri {
        val builder = Uri.Builder().scheme("content").authority(Libre3KeyProvider.AUTHORITY)
        segments.forEach { builder.appendPath(it) }
        return builder.build()
    }

    private fun read(uri: Uri): ByteArray =
        ParcelFileDescriptor.AutoCloseInputStream(provider.openFile(uri, "r")!!).use { it.readBytes() }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun theManifestListsThirtySevenFiles() {
        assertThat(manifest).hasSize(37)
    }

    @Test
    fun everyFileIsServedWithTheExpectedHash() {
        manifest.forEach { (name, hash) ->
            assertThat(sha256(read(uri(name)))).isEqualTo(hash)
        }
    }

    @Test
    fun theAssetsHoldExactlyTheManifestFiles() {
        val assets = RuntimeEnvironment.getApplication().assets
        assertThat(assets.list("keymaterial").orEmpty().toSet()).isEqualTo(manifest.keys)
    }

    @Test
    fun writeModesAreRefused() {
        val name = manifest.keys.first()
        listOf("w", "wt", "wa", "rw", "rwt").forEach { mode ->
            assertThrows(SecurityException::class.java) { provider.openFile(uri(name), mode) }
        }
    }

    @Test
    fun anUnknownNameIsNotFound() {
        assertThrows(FileNotFoundException::class.java) { provider.openFile(uri("nothing.bin"), "r") }
    }

    @Test
    fun pathsAndOddNamesAreNotFound() {
        val name = manifest.keys.first()
        val bad = listOf(
            uri(),
            uri("keymaterial", name),
            uri("..", name),
            uri("../$name"),
            uri("."),
            uri(".."),
            uri(name, "extra"),
        )
        bad.forEach { badUri ->
            assertThrows(FileNotFoundException::class.java) { provider.openFile(badUri, "r") }
        }
    }

    @Test
    fun noCopyIsLeftOnDisk() {
        manifest.keys.forEach { read(uri(it)) }
        val app = RuntimeEnvironment.getApplication()
        assertThat(app.cacheDir.listFiles().orEmpty().toList()).isEmpty()
        assertThat(app.filesDir.listFiles().orEmpty().toList()).isEmpty()
        assertThat(app.noBackupFilesDir.listFiles().orEmpty().toList()).isEmpty()
    }

    @Test
    fun theTypeIsBinaryForServedNamesOnly() {
        assertThat(provider.getType(uri(manifest.keys.first()))).isEqualTo("application/octet-stream")
        assertThat(provider.getType(uri("nothing.bin"))).isNull()
        assertThat(provider.getType(uri())).isNull()
    }

    @Test
    fun thereIsNoTable() {
        assertThat(provider.query(uri(manifest.keys.first()), null, null, null, null)).isNull()
    }

    @Test
    fun changesAreRefused() {
        val u = uri(manifest.keys.first())
        assertThrows(UnsupportedOperationException::class.java) { provider.insert(u, ContentValues()) }
        assertThrows(UnsupportedOperationException::class.java) { provider.update(u, ContentValues(), null, null) }
        assertThrows(UnsupportedOperationException::class.java) { provider.delete(u, null, null) }
    }

    @Test
    fun theManifestHasOneOpenProviderAndNothingElse() {
        val app = RuntimeEnvironment.getApplication()
        val flags = PackageManager.GET_PROVIDERS or PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PERMISSIONS
        val info = app.packageManager.getPackageInfo(app.packageName, flags)
        val providers = info.providers.orEmpty().toList()
        assertThat(providers).hasSize(1)
        val p = providers.single()
        assertThat(p.authority).isEqualTo(Libre3KeyProvider.AUTHORITY)
        assertThat(p.exported).isTrue()
        assertThat(p.readPermission).isNull()
        assertThat(p.writePermission).isNull()
        assertThat(p.grantUriPermissions).isFalse()
        assertThat(info.activities.orEmpty().toList()).isEmpty()
        assertThat(info.services.orEmpty().toList()).isEmpty()
        assertThat(info.receivers.orEmpty().toList()).isEmpty()
        assertThat(info.requestedPermissions.orEmpty().toList()).isEmpty()
    }
}
