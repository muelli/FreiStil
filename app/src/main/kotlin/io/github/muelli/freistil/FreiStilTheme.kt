// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/** Material 3 theme. Fixed colours, no dynamic colour, so screenshots do not depend on the device. */
@Composable
fun FreiStilTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colors, content = content)
}
