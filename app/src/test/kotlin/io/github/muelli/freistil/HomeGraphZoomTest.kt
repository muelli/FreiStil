// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12h4, rule 3). Read-only for the implementing worker.
// D49: a two-finger pinch on the graph snaps once per gesture to the next span. Spreading the
// fingers zooms in, pinching them together zooms out. A small pinch changes nothing.
// D93: a pinch that snaps does not also scroll, though two fingers now scroll (WP34).
package io.github.muelli.freistil

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeGraphZoomTest {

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

    // Two fingers move apart (positive [to] > [from]) or together, symmetric around the centre.
    private fun pinchOnGraph(from: Float, to: Float) {
        compose.onNodeWithContentDescription("Glucose graph").performTouchInput {
            val c = center
            pinch(
                start0 = Offset(c.x - from, c.y),
                end0 = Offset(c.x - to, c.y),
                start1 = Offset(c.x + from, c.y),
                end1 = Offset(c.x + to, c.y),
            )
        }
    }

    @Test
    fun spreadingTwoFingersZoomsInOneStep() {
        show(live)
        pinchOnGraph(from = 60f, to = 300f)
        assertThat(windows).hasSize(1)
        assertThat(windows.single().span).isEqualTo(Libre3GraphSpan.H6)
    }

    @Test
    fun pinchingTwoFingersTogetherZoomsOutOneStep() {
        show(live)
        pinchOnGraph(from = 300f, to = 60f)
        assertThat(windows).containsExactly(Libre3GraphWindow(Libre3GraphSpan.H24, null))
    }

    @Test
    fun aVeryWidePinchStillSnapsOnlyOneStep() {
        show(live)
        pinchOnGraph(from = 20f, to = 480f)
        assertThat(windows).hasSize(1)
        assertThat(windows.single().span).isEqualTo(Libre3GraphSpan.H6)
    }

    @Test
    fun aSmallPinchChangesNothing() {
        show(live)
        pinchOnGraph(from = 200f, to = 220f)
        assertThat(windows).isEmpty()
    }

    @Test
    fun atThreeHoursSpreadingChangesNothing() {
        show(live.copy(graphSpan = Libre3GraphSpan.H3, graphFromMs = NOW - 3 * HOUR))
        pinchOnGraph(from = 60f, to = 300f)
        assertThat(windows).isEmpty()
    }

    @Test
    fun atTwentyFourHoursPinchingTogetherChangesNothing() {
        show(live.copy(graphSpan = Libre3GraphSpan.H24, graphFromMs = NOW - 24 * HOUR))
        pinchOnGraph(from = 300f, to = 60f)
        assertThat(windows).isEmpty()
    }
}
