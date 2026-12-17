// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP49c1, rule 3). Read-only for the implementing worker.
// D117: a navigation bar under 600 dp, a rail from 600 dp, an expanded rail from 1200 dp.
package io.github.muelli.freistil

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Shared steps for the window sizes below.
internal typealias MainRule = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

internal fun MainRule.navItem(label: String): SemanticsNodeInteraction =
    onNode(hasText(label) and hasClickAction() and SemanticsMatcher.keyIsDefined(
        androidx.compose.ui.semantics.SemanticsProperties.Selected,
    ))

internal fun MainRule.navItemCount(label: String): Int =
    onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().size

internal fun MainRule.waitForText(text: String) {
    waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
}

internal fun MainRule.systemBack() {
    waitForIdle()
    runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
    waitForIdle()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WindowWidthTest {

    @Test
    fun theFiveWidthClasses() {
        assertThat(Libre3WindowWidth.of(599)).isEqualTo(Libre3WindowWidth.COMPACT)
        assertThat(Libre3WindowWidth.of(600)).isEqualTo(Libre3WindowWidth.MEDIUM)
        assertThat(Libre3WindowWidth.of(839)).isEqualTo(Libre3WindowWidth.MEDIUM)
        assertThat(Libre3WindowWidth.of(840)).isEqualTo(Libre3WindowWidth.EXPANDED)
        assertThat(Libre3WindowWidth.of(1199)).isEqualTo(Libre3WindowWidth.EXPANDED)
        assertThat(Libre3WindowWidth.of(1200)).isEqualTo(Libre3WindowWidth.LARGE)
        assertThat(Libre3WindowWidth.of(1599)).isEqualTo(Libre3WindowWidth.LARGE)
        assertThat(Libre3WindowWidth.of(1600)).isEqualTo(Libre3WindowWidth.EXTRA_LARGE)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class PhoneNavigationTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun theBarHasTheTopLevelScreens() {
        listOf("Home", "Statistics", "Logbook", "Settings").forEach { compose.navItem(it).assertIsDisplayed() }
        compose.navItem("Home").assertIsSelected()
        compose.navItem("Settings").assertIsNotSelected()
        // Without a sensor there are no sensor details.
        assertThat(compose.navItemCount("Sensor")).isEqualTo(0)
    }

    @Test
    fun theBarIsAtTheBottom() {
        val home = compose.navItem("Home").getUnclippedBoundsInRoot()
        assertThat(home.top.value).isGreaterThan(700f)
    }

    @Test
    fun theHomeScreenHasNoSecondSetOfButtons() {
        // The bar replaces the icon buttons at the top.
        compose.onNodeWithContentDescription("Settings").assertDoesNotExist()
        compose.onNodeWithContentDescription("Statistics").assertDoesNotExist()
        compose.onNodeWithContentDescription("Logbook").assertDoesNotExist()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun theSettingsAreATopLevelScreen() {
        compose.navItem("Settings").performClick()
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
        compose.navItem("Settings").assertIsSelected()
        compose.navItem("Home").assertIsNotSelected()
        // No back button. The system back returns.
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.systemBack()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        compose.navItem("Home").assertIsSelected()
    }

    @Test
    fun theStatisticsAreATopLevelScreen() {
        compose.navItem("Statistics").performClick()
        compose.waitForText("7 days")
        compose.navItem("Statistics").assertIsSelected()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
    }

    @Test
    fun theLogbookIsATopLevelScreen() {
        compose.navItem("Logbook").performClick()
        compose.waitForText("No notes yet")
        compose.navItem("Logbook").assertIsSelected()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add note").assertIsDisplayed()
    }

    @Test
    fun anEditorHidesTheBarAndHasBack() {
        compose.navItem("Logbook").performClick()
        compose.waitForText("No notes yet")
        compose.onNodeWithContentDescription("Add note").performClick()
        compose.waitForIdle()
        assertThat(compose.navItemCount("Home")).isEqualTo(0)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForText("No notes yet")
        compose.navItem("Logbook").assertIsSelected()
    }

    @Test
    fun theRemindersHideTheBar() {
        compose.navItem("Settings").performClick()
        compose.onNodeWithText("Reminders").performScrollTo().performClick()
        compose.waitForText("No reminders yet")
        assertThat(compose.navItemCount("Home")).isEqualTo(0)
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    }

    @Test
    fun theScanScreenHidesTheBar() {
        compose.onNodeWithText("Scan sensor").performClick()
        compose.waitForIdle()
        assertThat(compose.navItemCount("Home")).isEqualTo(0)
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class PhoneNavigationInsetsTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun theBarStaysAboveTheSystemNavigationBar() {
        // 60 px at xxhdpi is 20 dp.
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 120, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 60))
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets) }
        compose.waitForIdle()
        val home = compose.navItem("Home").getUnclippedBoundsInRoot()
        assertThat(home.bottom.value).isAtMost(891f - 20f)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w700dp-h1000dp-mdpi")
class TabletNavigationTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun aRailAtTheStartEdge() {
        listOf("Home", "Statistics", "Logbook", "Settings").forEach { compose.navItem(it).assertIsDisplayed() }
        val home = compose.navItem("Home").getUnclippedBoundsInRoot()
        // Narrow, at the top.
        assertThat(home.left.value).isLessThan(40f)
        assertThat(home.right.value).isAtMost(120f)
        assertThat(home.top.value).isLessThan(500f)
        compose.navItem("Home").assertIsSelected()
    }

    @Test
    fun theRailStaysOnAnEditor() {
        compose.navItem("Logbook").performClick()
        compose.waitForText("No notes yet")
        compose.onNodeWithContentDescription("Add note").performClick()
        compose.waitForIdle()
        // The editor belongs to the logbook.
        compose.navItem("Logbook").assertIsSelected()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    }

    @Test
    fun theRemindersBelongToTheSettings() {
        compose.navItem("Settings").performClick()
        compose.onNodeWithText("Reminders").performScrollTo().performClick()
        compose.waitForIdle()
        compose.navItem("Settings").assertIsSelected()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1400dp-h900dp-mdpi")
class DesktopNavigationTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun aLargeWindowExpandsTheRail() {
        val home = compose.navItem("Home").getUnclippedBoundsInRoot()
        // Expanded items put the label beside the icon.
        assertThat(home.right.value - home.left.value).isGreaterThan(150f)
        assertThat(home.top.value).isLessThan(500f)
    }

    @Test
    fun thePanesStayBesideTheRail() {
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        compose.onNodeWithText("7 days").assertIsDisplayed()
        val rail = compose.navItem("Home").getUnclippedBoundsInRoot()
        val home = compose.onNodeWithText("No sensor connected").getUnclippedBoundsInRoot()
        assertThat(home.left.value).isAtLeast(rail.right.value)
    }
}
