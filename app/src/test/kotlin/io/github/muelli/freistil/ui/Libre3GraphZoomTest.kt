// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12h4, rule 3). Read-only for the implementing worker.
// D49: a pinch snaps to the next span (3, 6, 12, 24 h). The time under the pinch centre stays in
// place where the scroll limits of D48 allow. At 3 h and at 24 h the window does not change.
package io.github.muelli.freistil.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3GraphZoomTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val HOUR = 3_600_000L
        const val OLDEST = NOW - 48 * HOUR
    }

    private val live12 = Libre3GraphWindow(Libre3GraphSpan.H12, null)

    private fun zoom(window: Libre3GraphWindow, zoomIn: Boolean, centreMs: Long, oldestMs: Long? = OLDEST) =
        Libre3GraphGeometry.zoom(window, zoomIn, centreMs, NOW, oldestMs)

    @Test
    fun zoomingInHalvesTheSpanAroundTheCentre() {
        assertThat(zoom(live12, zoomIn = true, centreMs = NOW - 6 * HOUR))
            .isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H6, NOW - 3 * HOUR))
    }

    @Test
    fun zoomingInAtTheLiveEdgeStaysLive() {
        assertThat(zoom(live12, zoomIn = true, centreMs = NOW)).isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H6, null))
    }

    @Test
    fun zoomingOutOfALiveWindowStaysLive() {
        assertThat(zoom(live12, zoomIn = false, centreMs = NOW - 6 * HOUR))
            .isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H24, null))
    }

    @Test
    fun zoomingOutOfAScrolledWindowKeepsTheCentre() {
        val window = Libre3GraphWindow(Libre3GraphSpan.H6, NOW - 24 * HOUR)
        assertThat(zoom(window, zoomIn = false, centreMs = NOW - 27 * HOUR))
            .isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H12, NOW - 21 * HOUR))
    }

    @Test
    fun zoomingOutStopsAtTheOldestReading() {
        val window = Libre3GraphWindow(Libre3GraphSpan.H6, NOW - 14 * HOUR)
        // The centre would give an end at NOW - 11 h. The oldest reading plus 12 h is NOW - 8 h.
        assertThat(zoom(window, zoomIn = false, centreMs = NOW - 17 * HOUR, oldestMs = NOW - 20 * HOUR))
            .isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H12, NOW - 8 * HOUR))
    }

    @Test
    fun theSmallestSpanDoesNotZoomIn() {
        val window = Libre3GraphWindow(Libre3GraphSpan.H3, NOW - 10 * HOUR)
        assertThat(zoom(window, zoomIn = true, centreMs = NOW - 11 * HOUR)).isEqualTo(window)
    }

    @Test
    fun theLargestSpanDoesNotZoomOut() {
        val window = Libre3GraphWindow(Libre3GraphSpan.H24, NOW - 10 * HOUR)
        assertThat(zoom(window, zoomIn = false, centreMs = NOW - 20 * HOUR)).isEqualTo(window)
    }

    @Test
    fun aCentreOutsideTheWindowIsClamped() {
        assertThat(zoom(live12, zoomIn = true, centreMs = NOW + 5 * HOUR))
            .isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H6, null))
    }

    @Test
    fun withoutReadingsTheWindowStaysLive() {
        assertThat(zoom(live12, zoomIn = false, centreMs = NOW - 6 * HOUR, oldestMs = null))
            .isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H24, null))
    }

    @Test
    fun thePinchThresholdsAreTheAgreedOnes() {
        assertThat(Libre3GraphGeometry.ZOOM_IN_FACTOR).isEqualTo(1.25f)
        assertThat(Libre3GraphGeometry.ZOOM_OUT_FACTOR).isEqualTo(0.8f)
    }
}
