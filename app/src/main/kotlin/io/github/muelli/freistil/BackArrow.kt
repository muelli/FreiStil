// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Composable
internal fun BackArrow() {
    // The Unicode arrows do not mirror. Right-to-left needs the other one.
    val arrow = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "→" else "←"
    Text(arrow, style = MaterialTheme.typography.titleLarge)
}
