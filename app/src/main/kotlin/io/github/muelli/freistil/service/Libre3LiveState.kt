// SPDX-License-Identifier: AGPL-3.0-or-later
// The live sensor phase, shared between the service and the screen.
package io.github.muelli.freistil.service

import io.github.muelli.freistil.protocol.Libre3WarmupState
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The service writes [warmup]. The screen reads it.
 *
 * It falls back to IDLE when the service stops.
 */
object Libre3LiveState {
    val warmup = MutableStateFlow(Libre3WarmupState(Libre3WarmupState.Phase.IDLE))
}
