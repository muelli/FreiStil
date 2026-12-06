// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP37, rule 3). Read-only for the implementing worker.
// D99: while two fingers are down, the points follow them, within the scroll limits.
// At lift the window changes once (D93) and the drawn shift goes back to zero.
package io.github.muelli.freistil

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeGraphPanTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        // HomeSamples: NOW is 2027-01-15 12:00 UTC.
        const val NOW = 1_800_014_400_000L
        const val HOUR = 3_600_000L
        const val GRAPH = "Glucose graph"
    }

    private val windows = mutableListOf<Libre3GraphWindow>()

    // Live 12 h with 48 h of older readings, so a scroll back in time is allowed.
    private val live = HomeSamples.fresh.copy(oldestMs = NOW - 48 * HOUR)

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    // The test keeps the shown data; only the gesture changes the picture.
    private fun show(ui: Libre3HomeUi) {
        compose.setContent { FreiStilTheme { HomeScreen(ui, onWindow = { windows.add(it) }) } }
    }

    private fun image(): ImageBitmap = compose.onNodeWithContentDescription(GRAPH).captureToImage()

    // Counts the pixels that differ between two images of the same size.
    private fun differing(a: ImageBitmap, b: ImageBitmap): Int {
        val pa = a.toPixelMap()
        val pb = b.toPixelMap()
        var n = 0
        for (y in 0 until a.height) for (x in 0 until a.width) if (pa[x, y] != pb[x, y]) n++
        return n
    }

    // Two fingers go down and move by [dx] px in ten steps. They stay down.
    private fun twoFingersDownAndMove(dx: Float) {
        compose.onNodeWithContentDescription(GRAPH).performTouchInput {
            val y = height / 2f
            down(0, Offset(centerX - 60f, y))
            down(1, Offset(centerX + 60f, y))
            repeat(10) {
                updatePointerBy(0, Offset(dx / 10, 0f))
                updatePointerBy(1, Offset(dx / 10, 0f))
                move()
            }
        }
        compose.waitForIdle()
    }

    private fun liftBoth() {
        compose.onNodeWithContentDescription(GRAPH).performTouchInput {
            up(0)
            up(1)
        }
        compose.waitForIdle()
    }

    @Test
    fun thePointsMoveWhileTwoFingersDragBackInTime() {
        show(live)
        val before = image()
        twoFingersDownAndMove(300f)
        assertThat(differing(before, image())).isGreaterThan(100)
        assertThat(windows).isEmpty()
    }

    @Test
    fun atLiftTheWindowChangesOnceAndTheShiftEnds() {
        show(live)
        val before = image()
        twoFingersDownAndMove(300f)
        liftBoth()
        assertThat(windows).hasSize(1)
        // The test does not apply the new window, so the picture is the old one again.
        assertThat(differing(before, image())).isEqualTo(0)
    }

    @Test
    fun aLiveWindowDoesNotMoveIntoTheFuture() {
        show(live)
        val before = image()
        twoFingersDownAndMove(-300f)
        assertThat(differing(before, image())).isEqualTo(0)
        liftBoth()
    }

    @Test
    fun withoutOlderReadingsThePointsStayPut() {
        show(live.copy(oldestMs = NOW - HOUR))
        val before = image()
        twoFingersDownAndMove(300f)
        assertThat(differing(before, image())).isEqualTo(0)
        liftBoth()
    }
}
