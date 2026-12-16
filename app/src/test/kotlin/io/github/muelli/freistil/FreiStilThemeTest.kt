// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP49a, rule 3). Read-only for the implementing worker.
// D117: Expressive theme, wallpaper colours with a switch, fixed chart colours from #1B5E20.
package io.github.muelli.freistil

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.settings.Libre3Settings
import io.github.muelli.freistil.settings.SettingsScreen
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class FreiStilThemeTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = RuntimeEnvironment.getApplication()

    // The roles the screens use most.
    private fun roles(s: ColorScheme): List<Color> = listOf(
        s.primary, s.onPrimary, s.primaryContainer, s.secondary, s.tertiary, s.error,
        s.background, s.surface, s.onSurface, s.onSurfaceVariant, s.outlineVariant, s.surfaceContainer,
    )

    private fun assertSame(actual: ColorScheme?, expected: ColorScheme) {
        assertThat(actual).isNotNull()
        assertThat(roles(actual!!)).isEqualTo(roles(expected))
    }

    @Test
    fun theFixedSchemeComesFromTheLauncherGreen() {
        // Generator output.
        val light = FreiStilColors.light
        assertThat(light.primary).isEqualTo(Color(0xFF3C6939))
        assertThat(light.tertiary).isEqualTo(Color(0xFF38656A))
        assertThat(light.error).isEqualTo(Color(0xFFBA1A1A))
        assertThat(light.background).isEqualTo(Color(0xFFF7FBF1))
        assertThat(light.surface).isEqualTo(Color(0xFFF7FBF1))
        val dark = FreiStilColors.dark
        assertThat(dark.primary).isEqualTo(Color(0xFFA1D399))
        assertThat(dark.tertiary).isEqualTo(Color(0xFFA0CFD4))
        assertThat(dark.error).isEqualTo(Color(0xFFFFB4AB))
        assertThat(dark.background).isEqualTo(Color(0xFF10140F))
        assertThat(dark.surface).isEqualTo(Color(0xFF10140F))
    }

    @Test
    fun withoutWallpaperColoursTheThemeIsTheFixedScheme() {
        var scheme: ColorScheme? = null
        var chart: ColorScheme? = null
        compose.setContent {
            FreiStilTheme(dynamicColor = false) {
                scheme = MaterialTheme.colorScheme
                chart = FreiStilTheme.chartColors
            }
        }
        compose.waitForIdle()
        assertSame(scheme, FreiStilColors.light)
        assertSame(chart, FreiStilColors.light)
    }

    @Test
    fun theDefaultIsTheFixedScheme() {
        // Not the device colours.
        var scheme: ColorScheme? = null
        compose.setContent { FreiStilTheme { scheme = MaterialTheme.colorScheme } }
        compose.waitForIdle()
        assertSame(scheme, FreiStilColors.light)
    }

    @Test
    @Config(qualifiers = "night")
    fun theNightUsesTheDarkScheme() {
        var scheme: ColorScheme? = null
        var chart: ColorScheme? = null
        compose.setContent {
            FreiStilTheme(dynamicColor = false) {
                scheme = MaterialTheme.colorScheme
                chart = FreiStilTheme.chartColors
            }
        }
        compose.waitForIdle()
        assertSame(scheme, FreiStilColors.dark)
        assertSame(chart, FreiStilColors.dark)
    }

    @Test
    fun wallpaperColoursChangeTheThemeButNotTheCharts() {
        var scheme: ColorScheme? = null
        var wallpaper: ColorScheme? = null
        var chart: ColorScheme? = null
        compose.setContent {
            FreiStilTheme(dynamicColor = true) {
                scheme = MaterialTheme.colorScheme
                wallpaper = dynamicLightColorScheme(LocalContext.current)
                chart = FreiStilTheme.chartColors
            }
        }
        compose.waitForIdle()
        assertSame(scheme, wallpaper!!)
        assertSame(chart, FreiStilColors.light)
    }

    @Test
    @Config(qualifiers = "night")
    fun wallpaperColoursAtNight() {
        var scheme: ColorScheme? = null
        var wallpaper: ColorScheme? = null
        var chart: ColorScheme? = null
        compose.setContent {
            FreiStilTheme(dynamicColor = true) {
                scheme = MaterialTheme.colorScheme
                wallpaper = dynamicDarkColorScheme(LocalContext.current)
                chart = FreiStilTheme.chartColors
            }
        }
        compose.waitForIdle()
        assertSame(scheme, wallpaper!!)
        assertSame(chart, FreiStilColors.dark)
    }

    @Test
    fun theMotionIsExpressive() {
        var motion: MotionScheme? = null
        compose.setContent { FreiStilTheme { motion = MaterialTheme.motionScheme } }
        compose.waitForIdle()
        val expressive = MotionScheme.expressive()
        assertThat(motion!!.defaultSpatialSpec<Float>()).isEqualTo(expressive.defaultSpatialSpec<Float>())
        assertThat(motion!!.fastSpatialSpec<Float>()).isEqualTo(expressive.fastSpatialSpec<Float>())
        // The check must tell the two apart.
        assertThat(expressive.defaultSpatialSpec<Float>())
            .isNotEqualTo(MotionScheme.standard().defaultSpatialSpec<Float>())
    }

    @Test
    fun theSettingIsOnByDefaultAndKept() {
        assertThat(Libre3Settings.KEY_DYNAMIC_COLOR).isEqualTo("dynamic_color")
        assertThat(Libre3Settings(context).dynamicColor).isTrue()
        Libre3Settings(context).dynamicColor = false
        assertThat(Libre3Settings(context).dynamicColor).isFalse()
        Libre3Settings(context).dynamicColor = true
        assertThat(Libre3Settings(context).dynamicColor).isTrue()
    }

    private val switched = mutableListOf<Boolean>()

    private fun showSettings(dynamicColor: Boolean?) {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    dynamicColor = dynamicColor,
                    onDynamicColor = { switched += it },
                )
            }
        }
    }

    @Test
    fun theSwitchShowsAndReportsTheChoice() {
        showSettings(dynamicColor = true)
        compose.onNodeWithText("Appearance").performScrollTo()
        compose.onNodeWithText("Wallpaper colours").performScrollTo().assertIsOn().performClick()
        assertThat(switched).containsExactly(false)
    }

    @Test
    fun theSwitchShowsOff() {
        showSettings(dynamicColor = false)
        compose.onNodeWithText("Wallpaper colours").performScrollTo().assertIsOff().performClick()
        assertThat(switched).containsExactly(true)
    }

    @Test
    fun withoutAValueTheSwitchIsHidden() {
        showSettings(dynamicColor = null)
        assertThat(compose.onAllNodesWithTextCount("Wallpaper colours")).isEqualTo(0)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size

    // The window behind the first frame.
    private fun windowBackground(): Int {
        assertThat(context.applicationInfo.theme).isEqualTo(R.style.Theme_FreiStil)
        val themed = android.view.ContextThemeWrapper(context, R.style.Theme_FreiStil)
        val a = themed.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        val colour = a.getColor(0, 0)
        a.recycle()
        return colour
    }

    @Test
    fun theWindowIsLightByDay() {
        assertThat(windowBackground()).isEqualTo(FreiStilColors.light.background.toArgb())
    }

    @Test
    @Config(qualifiers = "night")
    fun theWindowIsDarkAtNight() {
        assertThat(windowBackground()).isEqualTo(FreiStilColors.dark.background.toArgb())
    }
}
