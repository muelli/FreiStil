// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP41, rule 3). Read-only for the implementing worker.
// D105, mouse and keyboard on the graph: a sideways scroll (touchpad, tilt wheel) moves the window
// by one twelfth of its span per step. Ctrl and the wheel zoom one step; wheel up zooms in.
// A plain vertical wheel is left to the page, which scrolls. Plus and minus keys also zoom.
package io.github.muelli.freistil

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.google.common.truth.Truth.assertThat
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
class HomeGraphWheelTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        // HomeSamples: NOW is 2027-01-15 12:00 UTC.
        const val NOW = 1_800_014_400_000L
        const val HOUR = 3_600_000L
    }

    private val windows = mutableListOf<Libre3GraphWindow>()

    private val live = HomeSamples.fresh.copy(oldestMs = NOW - 48 * HOUR)

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun show(ui: Libre3HomeUi) {
        compose.setContent { FreiStilTheme { HomeScreen(ui, onWindow = { windows.add(it) }) } }
    }

    private fun graph() = compose.onNodeWithContentDescription("Glucose graph")

    @Test
    fun aSidewaysScrollToTheLeftMovesBackInTime() {
        show(live)
        graph().performMouseInput {
            moveTo(center)
            scroll(-3f, ScrollWheel.Horizontal)
        }
        // 12 h span: one step is one hour.
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H12, NOW - 3 * HOUR))
    }

    @Test
    fun aSidewaysScrollToTheRightOfALiveWindowChangesNothing() {
        show(live)
        graph().performMouseInput {
            moveTo(center)
            scroll(2f, ScrollWheel.Horizontal)
        }
        assertThat(windows).isEmpty()
    }

    @Test
    fun aPlainVerticalWheelLeavesTheWindow() {
        show(live)
        graph().performMouseInput {
            moveTo(center)
            scroll(1f, ScrollWheel.Vertical)
        }
        assertThat(windows).isEmpty()
    }

    @Test
    fun ctrlAndWheelUpZoomsIn() {
        show(live)
        graph().performMultiModalInput {
            key { keyDown(Key.CtrlLeft) }
            mouse {
                moveTo(Offset(width - 2f, height / 2f))
                scroll(-1f, ScrollWheel.Vertical)
            }
            key { keyUp(Key.CtrlLeft) }
        }
        assertThat(windows).hasSize(1)
        assertThat(windows.single().span).isEqualTo(Libre3GraphSpan.H6)
    }

    @Test
    fun ctrlAndWheelDownZoomsOut() {
        show(live)
        graph().performMultiModalInput {
            key { keyDown(Key.CtrlLeft) }
            mouse {
                moveTo(center)
                scroll(1f, ScrollWheel.Vertical)
            }
            key { keyUp(Key.CtrlLeft) }
        }
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H24, null))
    }

    @Test
    fun plusAndMinusKeysZoom() {
        show(live)
        graph().requestFocus()
        graph().performKeyInput { pressKey(Key.Minus) }
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H24, null))
        windows.clear()
        graph().performKeyInput { pressKey(Key.Equals) }
        assertThat(windows.single().span).isEqualTo(Libre3GraphSpan.H6)
    }
}
