// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12h, rule 3). Read-only for the implementing worker.
// D48: scroll the graph in time, choose 3, 6, 12 or 24 h, point at it (tap, mouse hover, Left/Right
// with keyboard focus) to see the time and value of the nearest reading. "Go to now" returns live.
// D93 (WP34): a one-finger drag moves the marker and does not scroll. Two fingers scroll.
package io.github.muelli.freistil

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3GraphPoint
import io.github.muelli.freistil.ui.Libre3GraphSpan
import io.github.muelli.freistil.ui.Libre3GraphWindow
import io.github.muelli.freistil.ui.Libre3HomeUi
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeGraphTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        // HomeSamples: NOW is 2027-01-15 12:00 UTC.
        const val NOW = 1_800_014_400_000L
        const val HOUR = 3_600_000L
        const val GRAPH = "Glucose graph"
    }

    private val windows = mutableListOf<Libre3GraphWindow>()

    // Live 12 h; points every 5 minutes, first 00:00 (138 mg/dL), last 11:55 (123 mg/dL).
    private val live = HomeSamples.fresh.copy(oldestMs = NOW - 48 * HOUR)

    private val scrolled = live.copy(
        graphLive = false,
        graphFromMs = NOW - 18 * HOUR,
        graphToMs = NOW - 6 * HOUR,
        graph = listOf(Libre3GraphPoint(NOW - 17 * HOUR, 100), Libre3GraphPoint(NOW - 7 * HOUR, 150)),
    )

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun show(ui: Libre3HomeUi) {
        compose.setContent { FreiStilTheme { HomeScreen(ui, onWindow = { windows.add(it) }) } }
    }

    private fun graph() = compose.onNodeWithContentDescription(GRAPH)

    @Test
    fun aTapNearTheRightEdgeShowsTheNewestReading() {
        show(live)
        graph().performTouchInput { click(Offset(width - 2f, height / 2f)) }
        compose.onNodeWithText("11:55: 123 mg/dL").assertIsDisplayed()
    }

    @Test
    fun aTapNearTheLeftEdgeShowsTheOldestReadingOfTheWindow() {
        show(live)
        graph().performTouchInput { click(Offset(2f, height / 2f)) }
        compose.onNodeWithText("00:00: 138 mg/dL").assertIsDisplayed()
    }

    @Test
    fun theMarkerUsesTheChosenUnit() {
        show(live.copy(unit = Libre3GlucoseUnit.MMOL))
        graph().performTouchInput { click(Offset(width - 2f, height / 2f)) }
        compose.onNodeWithText("11:55: 6.8 mmol/L").assertIsDisplayed()
    }

    @Test
    fun aMouseHoverShowsTheReadingUnderThePointer() {
        show(live)
        graph().performMouseInput { moveTo(Offset(width - 2f, height / 2f)) }
        compose.onNodeWithText("11:55: 123 mg/dL").assertIsDisplayed()
    }

    @Test
    fun theKeyboardMovesTheMarkerReadingByReading() {
        show(live)
        graph().requestFocus()
        graph().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.onNodeWithText("11:55: 123 mg/dL").assertIsDisplayed()
        graph().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.onNodeWithText("11:50: 121 mg/dL").assertIsDisplayed()
        graph().performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNodeWithText("11:55: 123 mg/dL").assertIsDisplayed()
    }

    @Test
    fun leftAtTheOldestReadingScrollsBackHalfAWindow() {
        show(live)
        graph().performTouchInput { click(Offset(2f, height / 2f)) }
        graph().requestFocus()
        graph().performKeyInput { pressKey(Key.DirectionLeft) }
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H12, NOW - 6 * HOUR))
    }

    @Test
    fun rightAtTheNewestReadingOfALiveWindowChangesNothing() {
        show(live)
        graph().performTouchInput { click(Offset(width - 2f, height / 2f)) }
        graph().requestFocus()
        graph().performKeyInput { pressKey(Key.DirectionRight) }
        assertThat(windows).isEmpty()
    }

    @Test
    fun rightAtTheNewestReadingOfAScrolledWindowScrollsForwardHalfAWindow() {
        show(scrolled)
        graph().performTouchInput { click(Offset(width - 2f, height / 2f)) }
        graph().requestFocus()
        graph().performKeyInput { pressKey(Key.DirectionRight) }
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H12, null))
    }

    // Two fingers [gap] px apart move together by [dx] px in ten steps.
    private fun twoFingerDrag(dx: Float, gap: Float = 120f) {
        graph().performTouchInput {
            val y = height / 2f
            down(0, Offset(centerX - gap / 2, y))
            down(1, Offset(centerX + gap / 2, y))
            repeat(10) {
                updatePointerBy(0, Offset(dx / 10, 0f))
                updatePointerBy(1, Offset(dx / 10, 0f))
                move()
            }
            up(0)
            up(1)
        }
    }

    @Test
    fun aOneFingerDragMovesTheMarkerAndDoesNotScroll() {
        show(live)
        graph().performTouchInput { swipeRight(startX = 2f, endX = width - 2f) }
        compose.onNodeWithText("11:55: 123 mg/dL").assertIsDisplayed()
        assertThat(windows).isEmpty()
    }

    @Test
    fun theMarkerFollowsTheFingerWhileItIsDown() {
        show(live)
        graph().performTouchInput {
            down(Offset(width - 2f, height / 2f))
            moveTo(Offset(width / 2f, height / 2f))
            moveTo(Offset(2f, height / 2f))
        }
        compose.onNodeWithText("00:00: 138 mg/dL").assertIsDisplayed()
        graph().performTouchInput { moveTo(Offset(width - 2f, height / 2f)) }
        compose.onNodeWithText("11:55: 123 mg/dL").assertIsDisplayed()
        graph().performTouchInput { up() }
        compose.onNodeWithText("11:55: 123 mg/dL").assertIsDisplayed()
        assertThat(windows).isEmpty()
    }

    @Test
    fun aOneFingerDragInAScrolledWindowDoesNotScrollEither() {
        show(scrolled)
        graph().performTouchInput { swipeLeft(startX = width - 2f, endX = 2f) }
        compose.onNodeWithText("19:00: 100 mg/dL").assertIsDisplayed()
        assertThat(windows).isEmpty()
    }

    @Test
    fun twoFingersDraggedToTheRightScrollBackInTime() {
        show(live)
        twoFingerDrag(dx = 300f)
        assertThat(windows).hasSize(1)
        assertThat(windows.single().span).isEqualTo(Libre3GraphSpan.H12)
        assertThat(windows.single().endMs).isNotNull()
        assertThat(windows.single().endMs!!).isLessThan(NOW)
    }

    @Test
    fun twoFingersDraggedToTheLeftInAScrolledWindowScrollForward() {
        show(scrolled)
        twoFingerDrag(dx = -300f)
        assertThat(windows).hasSize(1)
        val end = windows.single().endMs
        assertThat(end == null || end > NOW - 6 * HOUR).isTrue()
    }

    @Test
    fun twoFingersDraggedToTheLeftInALiveWindowChangeNothing() {
        show(live)
        twoFingerDrag(dx = -300f)
        assertThat(windows.all { it.endMs == null }).isTrue()
    }

    @Test
    fun withoutOlderReadingsATwoFingerDragChangesNothing() {
        show(live.copy(oldestMs = NOW - HOUR))
        twoFingerDrag(dx = 300f)
        assertThat(windows.all { it.endMs == null }).isTrue()
    }

    @Test
    fun theFourSpansAreShownAndTheCurrentOneIsSelected() {
        show(live)
        compose.onNodeWithText("12 h").assertIsSelected()
        listOf("3 h", "6 h", "24 h").forEach { compose.onNodeWithText(it).assertIsDisplayed().assertIsNotSelected() }
    }

    @Test
    fun choosingASpanInALiveWindowStaysLive() {
        show(live)
        compose.onNodeWithText("6 h").performClick()
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H6, null))
    }

    @Test
    fun choosingASpanInAScrolledWindowKeepsItsEnd() {
        show(scrolled)
        compose.onNodeWithText("3 h").performClick()
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H3, NOW - 6 * HOUR))
    }

    @Test
    fun goToNowIsOnlyShownWhenScrolled() {
        show(live)
        compose.onNodeWithText("Go to now").assertDoesNotExist()
    }

    @Test
    fun goToNowReturnsToTheLiveEnd() {
        show(scrolled)
        compose.onNodeWithText("Go to now").performClick()
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H12, null))
    }

    @Test
    fun aScrolledWindowShowsItsOwnPoints() {
        show(scrolled)
        graph().performTouchInput { click(Offset(2f, height / 2f)) }
        compose.onNodeWithText("19:00: 100 mg/dL").assertIsDisplayed()
    }
}
