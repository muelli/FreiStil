// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d: crypto/Libre3TableSource.kt (commonMain) and crypto/Libre3TableSourceAndroid.kt (androidMain); the app installs the source (D1: no key material in the repository).
package io.github.muelli.freistil.protocol.crypto

/**
 * Supplies the bytes of the fixed key material files.
 */
interface Libre3KeyMaterialSource {
    /** Bytes of the file called [name], or null when absent. */
    fun read(name: String): ByteArray?

    /** True when the file called [name] is present. Must not read the bytes. */
    fun has(name: String): Boolean

    companion object {
        /** Reads "/keymaterial/" + name from the classpath. */
        val CLASSPATH: Libre3KeyMaterialSource = object : Libre3KeyMaterialSource {
            override fun read(name: String): ByteArray? =
                Libre3RuntimeTables::class.java.getResourceAsStream("/keymaterial/$name")?.use { it.readBytes() }

            override fun has(name: String): Boolean =
                Libre3RuntimeTables::class.java.getResource("/keymaterial/$name") != null
        }

        /** Has nothing. [read] returns null and [has] returns false. */
        val NONE: Libre3KeyMaterialSource = object : Libre3KeyMaterialSource {
            override fun read(name: String): ByteArray? = null

            override fun has(name: String): Boolean = false
        }
    }
}

object Libre3KeyMaterial {
    const val STATIC_SCALAR = "static_scalar.bin"

    @Volatile
    var source: Libre3KeyMaterialSource = Libre3KeyMaterialSource.CLASSPATH
}

/**
 * Reads the bytes of one fixed table.
 *
 * A source must never make bytes up. Null means this part of the driver cannot run.
 */
internal fun libre3ReadTable(path: String): ByteArray? =
    Libre3KeyMaterial.source.read(path.substringAfterLast('/'))

/**
 * True when the table at [path] is present. It must not read the bytes.
 */
internal fun libre3HasTable(path: String): Boolean =
    Libre3KeyMaterial.source.has(path.substringAfterLast('/'))
