// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP41, rule 3). Read-only for the implementing worker.
// Desktop windowing (D105): window width classes at 600 and 840 dp (Material 3). A wide window shows
// home and statistics side by side. Other screens keep a readable width of 720 dp at most.
package io.github.muelli.freistil

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.stats.Libre3StatsRange
import io.github.muelli.freistil.stats.StatsScreen
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DesktopWidthClassTest {

    @Test
    fun theWidthClasses() {
        assertThat(Libre3WindowWidth.of(599)).isEqualTo(Libre3WindowWidth.COMPACT)
        assertThat(Libre3WindowWidth.of(600)).isEqualTo(Libre3WindowWidth.MEDIUM)
        assertThat(Libre3WindowWidth.of(839)).isEqualTo(Libre3WindowWidth.MEDIUM)
        assertThat(Libre3WindowWidth.of(840)).isEqualTo(Libre3WindowWidth.EXPANDED)
    }

    @Test
    fun aWindowResizeDoesNotRestartTheActivity() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java), PackageManager.GET_META_DATA,
        )
        val needed = ActivityInfo.CONFIG_SCREEN_SIZE or ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
            ActivityInfo.CONFIG_SCREEN_LAYOUT or ActivityInfo.CONFIG_ORIENTATION
        assertThat(info.configChanges and needed).isEqualTo(needed)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DesktopPartsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theHomeScreenCanHideItsStatisticsButton() {
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh, showStatistics = false) } }
        compose.onNodeWithText("123").assertIsDisplayed()
        compose.onNode(hasText("Statistics") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun theStatisticsCanHideTheirBackButton() {
        compose.setContent {
            FreiStilTheme {
                StatsScreen(
                    Libre3StatsRange.DAYS_7, null, Libre3GlucoseUnit.MGDL,
                    onRange = {}, onBack = {}, showBack = false,
                )
            }
        }
        compose.onNodeWithText("7 days").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-mdpi")
class DesktopWideWindowTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun aWideWindowShowsHomeAndStatisticsSideBySide() {
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        compose.onNodeWithText("7 days").assertIsDisplayed()
        compose.onNode(hasText("Statistics") and hasClickAction()).assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
    }

    @Test
    fun otherScreensKeepAReadableWidth() {
        compose.onNodeWithContentDescription("Settings").performClick()
        val bounds = compose.onNodeWithTag(CONTENT_TAG).getBoundsInRoot()
        assertThat((bounds.right - bounds.left).value).isAtMost(720f)
        // Centred in the window.
        assertThat(bounds.left.value).isGreaterThan(200f)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DesktopNarrowWindowTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun aPhoneWindowKeepsOnePane() {
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        compose.onNodeWithText("7 days").assertDoesNotExist()
    }
}
