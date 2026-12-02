// SPDX-License-Identifier: AGPL-3.0-or-later
// The import flow for key material (D52). The import runs on a worker thread.
package io.github.muelli.freistil.keymaterial

import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the key material comes from. */
enum class Libre3KeyMaterialState { BUNDLED, IMPORTED, MISSING }

/** The steps of the import screen. */
sealed interface Libre3ImportState {
    data class Idle(val imported: Boolean) : Libre3ImportState
    data object Checking : Libre3ImportState
    data object Done : Libre3ImportState
    data object Unreadable : Libre3ImportState
    data class Failed(val result: Libre3ImportResult) : Libre3ImportState
}

/** Runs one import and keeps its state for the screen. */
class Libre3ImportFlow(
    private val importZip: (InputStream) -> Libre3ImportResult,
    private val imported: () -> Boolean,
) {
    private val mutableState = MutableStateFlow<Libre3ImportState>(Libre3ImportState.Idle(imported()))
    val state: StateFlow<Libre3ImportState> = mutableState.asStateFlow()

    fun reset() {
        mutableState.value = Libre3ImportState.Idle(imported())
    }

    /** Blocks while the ZIP is read. Call it off the main thread. */
    fun import(open: () -> InputStream?) {
        mutableState.value = Libre3ImportState.Checking
        mutableState.value = outcome(open)
    }

    private fun outcome(open: () -> InputStream?): Libre3ImportState {
        // A missing or unopened stream cannot be read. Report it as unreadable.
        val stream = try {
            open()
        } catch (e: IOException) {
            null
        } ?: return Libre3ImportState.Unreadable
        return try {
            // The stream closes on every path, also when the import fails.
            val result = stream.use { importZip(it) }
            if (result == Libre3ImportResult.Done) Libre3ImportState.Done else Libre3ImportState.Failed(result)
        } catch (e: IOException) {
            Libre3ImportState.Unreadable
        }
    }
}
