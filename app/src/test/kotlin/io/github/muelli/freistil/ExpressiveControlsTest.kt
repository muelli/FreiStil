// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP49e, rule 3). Read-only for the implementing worker.
// D117: connected button groups (one row, one choice) and a LoadingIndicator (opt-in approved).
package io.github.muelli.freistil

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.scan.Libre3ScanState
import io.github.muelli.freistil.scan.ScanScreen
import io.github.muelli.freistil.stats.Libre3StatsRange
import io.github.muelli.freistil.stats.StatsScreen
import io.github.muelli.freistil.ui.Libre3GraphWindow
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ExpressiveControlsTest {

    @get:Rule
    val compose = createComposeRule()

    private val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
    private val indeterminate =
        SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate)

    // One row, one line per label, one choice.
    private fun assertOneConnectedRow(labels: List<String>, selected: String) {
        val tops = labels.map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top.value }
        assertThat(tops.max() - tops.min()).isLessThan(1f)
        for (label in labels) {
            val node = compose.onNodeWithText(label).assert(radio)
            if (label == selected) node.assertIsSelected() else node.assertIsNotSelected()
            // A wrapped label is two lines high.
            val text = compose.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertThat((text.bottom - text.top).value).isLessThan(30f)
            assertNotCut(label)
        }
    }

    // A cut label hides some text.
    private fun assertNotCut(label: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertThat(layouts.single().hasVisualOverflow).isFalse()
    }

    @Test
    fun theStatisticsRangesAreOneConnectedRow() {
        val ranges = mutableListOf<Libre3StatsRange>()
        compose.setContent {
            FreiStilTheme {
                StatsScreen(Libre3StatsRange.DAYS_7, null, Libre3GlucoseUnit.MGDL, onRange = { ranges += it }, onBack = {})
            }
        }
        assertOneConnectedRow(listOf("Today", "24 hours", "7 days", "30 days", "90 days"), selected = "7 days")
        compose.onNodeWithText("90 days").performClick()
        assertThat(ranges).containsExactly(Libre3StatsRange.DAYS_90)
    }

    @Test
    fun theGraphSpansAreOneConnectedRow() {
        val windows = mutableListOf<Libre3GraphWindow>()
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh, onWindow = { windows += it }) } }
        assertOneConnectedRow(listOf("3 h", "6 h", "12 h", "24 h"), selected = "12 h")
        compose.onNodeWithText("3 h").performClick()
        assertThat(windows.map { it.span.ms }).containsExactly(3 * 60 * 60_000L)
    }

    @Test
    fun theStatisticsShowALoadingIndicatorWhileTheyLoad() {
        compose.setContent {
            FreiStilTheme {
                StatsScreen(Libre3StatsRange.DAYS_7, null, Libre3GlucoseUnit.MGDL, onRange = {}, onBack = {})
            }
        }
        assertThat(compose.onAllNodes(indeterminate).fetchSemanticsNodes()).hasSize(1)
    }

    @Test
    fun theScanShowsALoadingIndicatorWhileItWaits() {
        compose.setContent { FreiStilTheme { ScanScreen(Libre3ScanState.Waiting, onBack = {}) } }
        assertThat(compose.onAllNodes(indeterminate).fetchSemanticsNodes()).hasSize(1)
    }

    @Test
    fun aFinishedScanShowsNoLoadingIndicator() {
        compose.setContent { FreiStilTheme { ScanScreen(Libre3ScanState.Done, onBack = {}) } }
        assertThat(compose.onAllNodes(indeterminate).fetchSemanticsNodes()).isEmpty()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class NarrowExpressiveControlsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theStatisticsRangeLabelsAreNotCutAt360Dp() {
        compose.setContent {
            FreiStilTheme {
                StatsScreen(Libre3StatsRange.DAYS_7, null, Libre3GlucoseUnit.MGDL, onRange = {}, onBack = {})
            }
        }
        for (label in listOf("Today", "24 hours", "7 days", "30 days", "90 days")) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertThat(layouts.single().hasVisualOverflow).isFalse()
        }
    }
}
