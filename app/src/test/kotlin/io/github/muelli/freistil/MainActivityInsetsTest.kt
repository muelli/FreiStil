// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP21, rule 3). Read-only for the implementing worker.
// D63: targetSdk 35 draws edge to edge. With a status bar of 120 px (40 dp at xxhdpi), no control
// may lie under it, on any screen. The navigation bar inset is set too, as on a phone.
package io.github.muelli.freistil

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityInsetsTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Before
    fun giveTheWindowSystemBars() {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 120, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 60))
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets) }
        compose.waitForIdle()
    }

    private fun assertBelowTheStatusBar(top: androidx.compose.ui.unit.Dp) {
        assertThat(top.value).isAtLeast(40.dp.value)
    }

    @Test
    fun theHomeScreenStartsBelowTheStatusBar() {
        // WP49c1: the title, as the icon buttons moved to the navigation bar.
        val title = compose.onNodeWithText("FreiStil").getUnclippedBoundsInRoot()
        assertBelowTheStatusBar(title.top)
    }

    @Test
    fun theSettingsScreenStartsBelowTheStatusBar() {
        compose.navItem("Settings").performClick()
        // WP49c1: the title, as a top-level screen has no back button.
        val title = compose.onNode(hasText("Settings") and !hasClickAction()).getUnclippedBoundsInRoot()
        assertBelowTheStatusBar(title.top)
    }

    @Test
    fun theScanScreenStartsBelowTheStatusBar() {
        compose.onNodeWithText("Scan sensor").performClick()
        val back = compose.onNodeWithContentDescription("Back").getUnclippedBoundsInRoot()
        assertBelowTheStatusBar(back.top)
    }
}
