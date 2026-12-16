// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

// The chart data keeps the fixed colours, even with wallpaper colours (D117).
private val LocalChartColors = staticCompositionLocalOf { FreiStilColors.light }

/**
 * Material 3 Expressive theme (D117). The wallpaper colours apply when [dynamicColor] is set.
 * The default is the fixed scheme, so screenshots do not depend on the device.
 * Dynamic colour needs Android 12 (API 31). The minimum SDK is 31, so it needs no check.
 */
@Composable
fun FreiStilTheme(dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && dark -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        dark -> FreiStilColors.dark
        else -> FreiStilColors.light
    }
    val charts = if (dark) FreiStilColors.dark else FreiStilColors.light
    CompositionLocalProvider(LocalChartColors provides charts) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}

/** The theme values that never follow the wallpaper. */
object FreiStilTheme {
    /** The fixed scheme for chart data. Use it for data colours only. */
    val chartColors: ColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalChartColors.current
}
