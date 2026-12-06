// SPDX-License-Identifier: AGPL-3.0-or-later
// WP35, D94: a composable state that loads again after each period while it is shown.
package io.github.muelli.freistil.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Loads [load] at once and again after each [periodMs]. Returns null until the first load ends.
 * A new key clears the value and loads at once. The loads stop when the composable leaves.
 */
@Composable
fun <T : Any> rememberRefreshed(
    vararg keys: Any?,
    periodMs: Long,
    context: CoroutineContext = Dispatchers.IO,
    load: suspend () -> T,
): T? {
    val latest by rememberUpdatedState(load)
    // A new key drops the old value.
    var value by remember(*keys) { mutableStateOf<T?>(null) }
    LaunchedEffect(*keys) {
        while (true) {
            // Read on main.
            val run = latest
            value = withContext(context) { run() }
            delay(periodMs)
        }
    }
    return value
}
