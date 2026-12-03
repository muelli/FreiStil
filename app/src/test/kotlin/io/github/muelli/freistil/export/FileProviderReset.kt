// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP24b). Test support only.
package io.github.muelli.freistil.export

import androidx.core.content.FileProvider

/**
 * androidx FileProvider keeps its paths in a static map (core 1.19.1, field sCache).
 * Robolectric gives each test a new cache folder in the same class loader. Clear the map first.
 */
object FileProviderReset {
    fun reset() {
        val field = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        val cache = field.get(null) as MutableMap<*, *>
        synchronized(cache) { cache.clear() }
    }
}
