// SPDX-License-Identifier: AGPL-3.0-or-later
// WP49c2, D117: one small top app bar for every screen except home.
package io.github.muelli.freistil

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

// Tag for UI tests.
const val TOP_BAR_TAG = "top_bar"

@Composable
fun FreiStilTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val back = stringResource(R.string.back)
    TopAppBar(
        title = {
            Text(title, modifier = Modifier.semantics { heading() })
        },
        modifier = modifier.testTag(TOP_BAR_TAG),
        navigationIcon = {
            if (onBack != null) {
                FreiStilIconButton(
                    icon = R.drawable.ic_symbol_arrow_back,
                    label = back,
                    onClick = onBack,
                )
            }
        },
        actions = actions,
        // Parent pads for system bars.
        windowInsets = WindowInsets(0),
    )
}
