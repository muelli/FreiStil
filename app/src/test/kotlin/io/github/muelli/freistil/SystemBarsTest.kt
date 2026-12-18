// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP51, rule 3).
// System bar icons follow the theme. The bar fills the gesture area.
package io.github.muelli.freistil

import android.app.Activity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.health.Libre3HealthPrivacyActivity
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun Activity.bars(): WindowInsetsControllerCompat =
    WindowCompat.getInsetsController(window, window.decorView)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SystemBarsTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    // Gesture navigation: 20 dp.
    private fun giveTheWindowSystemBars() {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 120, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 60))
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets) }
        compose.waitForIdle()
    }

    // Leaves: texts, controls.
    private fun lowestBottom(node: SemanticsNode): Float =
        if (node.children.isEmpty()) node.boundsInRoot.bottom else node.children.maxOf { lowestBottom(it) }

    @Test
    fun aLightThemeHasDarkStatusBarIcons() {
        assertThat(compose.activity.bars().isAppearanceLightStatusBars).isTrue()
    }

    @Test
    fun aLightThemeHasDarkNavigationBarIcons() {
        assertThat(compose.activity.bars().isAppearanceLightNavigationBars).isTrue()
    }

    @Test
    fun theNavigationBarFillsTheGestureArea() {
        giveTheWindowSystemBars()
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag(NAV_BAR_TAG).getUnclippedBoundsInRoot()
        assertThat(bar.bottom).isEqualTo(root.bottom)
        // The items stay above the gesture area.
        val home = compose.navItem("Home").getUnclippedBoundsInRoot()
        assertThat(home.bottom.value).isAtMost((root.bottom - 20.dp).value)
    }

    @Test
    fun aScreenWithoutTheBarStaysAboveTheNavigationBar() {
        giveTheWindowSystemBars()
        compose.onNodeWithText("Scan sensor").performClick()
        compose.waitForIdle()
        // A popup may add a second root. The window is the tallest.
        val root = compose.onAllNodes(isRoot()).fetchSemanticsNodes().maxBy { it.size.height }
        val lowest = with(compose.density) { lowestBottom(root).toDp() }
        val limit: Dp = with(compose.density) { root.size.height.toDp() } - 20.dp
        assertThat(lowest.value).isAtMost(limit.value)
    }

    @Test
    fun thePrivacyScreenHasDarkStatusBarIcons() {
        ActivityScenario.launch(Libre3HealthPrivacyActivity::class.java).use { scenario ->
            scenario.onActivity { assertThat(it.bars().isAppearanceLightStatusBars).isTrue() }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class DarkSystemBarsTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun aDarkThemeHasLightStatusBarIcons() {
        assertThat(compose.activity.bars().isAppearanceLightStatusBars).isFalse()
    }

    @Test
    fun aDarkThemeHasLightNavigationBarIcons() {
        assertThat(compose.activity.bars().isAppearanceLightNavigationBars).isFalse()
    }
}
