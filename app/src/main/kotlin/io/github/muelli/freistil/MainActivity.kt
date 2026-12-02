// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3HomeUi

// Placeholder until a later package loads the stored sensor and its readings.
private val NO_SENSOR = Libre3HomeUi(
    hasSensor = false,
    phase = Phase.IDLE,
    value = null,
    unit = Libre3GlucoseUnit.MGDL,
    trend = null,
    ageMinutes = null,
    stale = true,
    warmupRemainingMinutes = null,
    graph = emptyList(),
    graphFromMs = 0L,
    graphToMs = 0L,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FreiStilTheme { HomeScreen(NO_SENSOR) } }
    }
}
