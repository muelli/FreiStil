// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP49d3, rule 3). Read-only for the implementing worker.
// D117, desktop mode: a transparent caption bar on API 35 with the content below it.
// A logbook pane from 1600 dp.
package io.github.muelli.freistil

import android.view.WindowInsetsController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-mdpi")
class CaptionBarTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    private fun appearance(): Int = compose.activity.window.insetsController!!.systemBarsAppearance

    @Test
    fun theCaptionBarIsTransparent() {
        val flag = WindowInsetsController.APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND
        assertThat(appearance() and flag).isEqualTo(flag)
    }

    @Test
    fun aLightThemeHasDarkCaptionButtons() {
        val flag = WindowInsetsController.APPEARANCE_LIGHT_CAPTION_BARS
        assertThat(appearance() and flag).isEqualTo(flag)
    }

    @Test
    fun theContentStartsBelowTheCaptionBar() {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.captionBar(), Insets.of(0, 48, 0, 0))
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets) }
        compose.waitForIdle()
        // mdpi: 48 px are 48 dp.
        assertThat(compose.navItem("Home").getUnclippedBoundsInRoot().top.value).isAtLeast(48.dp.value)
        assertThat(compose.onNodeWithText("FreiStil").getUnclippedBoundsInRoot().top.value).isAtLeast(48.dp.value)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-night-mdpi")
class DarkCaptionBarTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun aDarkThemeHasLightCaptionButtons() {
        val appearance = compose.activity.window.insetsController!!.systemBarsAppearance
        assertThat(appearance and WindowInsetsController.APPEARANCE_LIGHT_CAPTION_BARS).isEqualTo(0)
        val flag = WindowInsetsController.APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND
        assertThat(appearance and flag).isEqualTo(flag)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1800dp-h1000dp-mdpi")
class ThreePaneTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun homeStatisticsAndLogbookSideBySide() {
        compose.waitForText("No notes yet")
        val home = compose.onNodeWithText("No sensor connected").getUnclippedBoundsInRoot()
        val stats = compose.onNodeWithText("7 days").getUnclippedBoundsInRoot()
        val logbook = compose.onNodeWithText("No notes yet").getUnclippedBoundsInRoot()
        assertThat(stats.left.value).isGreaterThan(home.right.value)
        assertThat(logbook.left.value).isGreaterThan(stats.right.value)
        // A top-level pane has no back button.
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
    }

    @Test
    fun theLogbookItemKeepsTheThreePanes() {
        compose.navItem("Logbook").performClick()
        compose.waitForText("No notes yet")
        compose.navItem("Logbook").assertIsSelected()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        compose.onNodeWithText("7 days").assertIsDisplayed()
    }

    @Test
    fun addNoteFromThePaneOpensTheEditorAndBackReturns() {
        compose.waitForText("No notes yet")
        compose.onNodeWithContentDescription("Add note").performClick()
        compose.waitForText("New note")
        compose.onNodeWithText("No sensor connected").assertDoesNotExist()
        compose.systemBack()
        compose.waitForText("No notes yet")
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1400dp-h900dp-mdpi")
class TwoPaneBelow1600Test {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun noLogbookPaneBelow1600Dp() {
        compose.onNodeWithText("7 days").assertIsDisplayed()
        compose.waitForIdle()
        compose.onNodeWithText("No notes yet").assertDoesNotExist()
    }
}
