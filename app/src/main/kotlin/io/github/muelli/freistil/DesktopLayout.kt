// SPDX-License-Identifier: AGPL-3.0-or-later
// Window width classes and panes for the desktop windowing (D105).
package io.github.muelli.freistil

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

// Width classes in dp.
enum class Libre3WindowWidth {
    COMPACT,
    MEDIUM,
    EXPANDED,
    LARGE,
    EXTRA_LARGE;

    companion object {
        fun of(widthDp: Int): Libre3WindowWidth = when {
            widthDp < 600 -> COMPACT
            widthDp < 840 -> MEDIUM
            widthDp < 1200 -> EXPANDED
            widthDp < 1600 -> LARGE
            else -> EXTRA_LARGE
        }
    }
}

// Test tag for ReadableWidth.
const val CONTENT_TAG = "content"

// Two panes with a divider.
@Composable
fun TwoPane(
    start: @Composable (Modifier) -> Unit,
    end: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxSize()) {
        start(Modifier.weight(1f).fillMaxHeight())
        VerticalDivider()
        end(Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
fun ThreePane(
    start: @Composable (Modifier) -> Unit,
    middle: @Composable (Modifier) -> Unit,
    end: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Equal widths. Dividers between panes.
    Row(modifier = modifier.fillMaxSize()) {
        start(Modifier.weight(1f).fillMaxHeight())
        VerticalDivider()
        middle(Modifier.weight(1f).fillMaxHeight())
        VerticalDivider()
        end(Modifier.weight(1f).fillMaxHeight())
    }
}

// Limits the width. The content stays centred.
@Composable
fun ReadableWidth(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // The inner box limits the width. The content fills it.
        Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxHeight().testTag(CONTENT_TAG)) {
            content()
        }
    }
}
