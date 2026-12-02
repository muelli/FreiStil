// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12h, rule 3). Read-only for the implementing worker.
// D48: the user scrolls the graph in time and points at it to see a value. Scrolling stops at the
// oldest stored reading and at now; within one minute of now the window becomes live again.
package io.github.muelli.freistil.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3GraphGeometryTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }

    private val points = listOf(
        Libre3GraphPoint(NOW - 30 * MINUTE, 100),
        Libre3GraphPoint(NOW - 20 * MINUTE, 110),
        Libre3GraphPoint(NOW - 10 * MINUTE, 120),
    )

    @Test
    fun theLiveToleranceIsOneMinute() {
        assertThat(Libre3GraphGeometry.LIVE_TOLERANCE_MS).isEqualTo(MINUTE)
    }

    @Test
    fun xAndTimeAreLinearOverTheWindow() {
        val from = NOW - HOUR
        assertThat(Libre3GraphGeometry.timeAt(0f, 600f, from, NOW)).isEqualTo(from)
        assertThat(Libre3GraphGeometry.timeAt(600f, 600f, from, NOW)).isEqualTo(NOW)
        assertThat(Libre3GraphGeometry.timeAt(300f, 600f, from, NOW)).isEqualTo(NOW - 30 * MINUTE)
        assertThat(Libre3GraphGeometry.xAt(NOW - 30 * MINUTE, 600f, from, NOW)).isWithin(0.01f).of(300f)
    }

    @Test
    fun aTimeOutsideTheWidthIsClamped() {
        val from = NOW - HOUR
        assertThat(Libre3GraphGeometry.timeAt(-50f, 600f, from, NOW)).isEqualTo(from)
        assertThat(Libre3GraphGeometry.timeAt(900f, 600f, from, NOW)).isEqualTo(NOW)
    }

    @Test
    fun theNearestPointIsFound() {
        assertThat(Libre3GraphGeometry.nearest(points, NOW - 22 * MINUTE)).isEqualTo(points[1])
        assertThat(Libre3GraphGeometry.nearest(points, NOW)).isEqualTo(points[2])
        assertThat(Libre3GraphGeometry.nearest(points, NOW - 2 * HOUR)).isEqualTo(points[0])
    }

    @Test
    fun aTieGoesToTheEarlierPoint() {
        assertThat(Libre3GraphGeometry.nearest(points, NOW - 25 * MINUTE)).isEqualTo(points[0])
    }

    @Test
    fun noPointsGiveNoNearestPoint() {
        assertThat(Libre3GraphGeometry.nearest(emptyList(), NOW)).isNull()
    }

    @Test
    fun stepMovesOnePointAndStopsAtTheEnds() {
        assertThat(Libre3GraphGeometry.step(points, points[1], forward = false)).isEqualTo(points[0])
        assertThat(Libre3GraphGeometry.step(points, points[1], forward = true)).isEqualTo(points[2])
        assertThat(Libre3GraphGeometry.step(points, points[0], forward = false)).isEqualTo(points[0])
        assertThat(Libre3GraphGeometry.step(points, points[2], forward = true)).isEqualTo(points[2])
    }

    @Test
    fun withoutASelectionStepStartsAtTheNewestPoint() {
        assertThat(Libre3GraphGeometry.step(points, null, forward = false)).isEqualTo(points[2])
        assertThat(Libre3GraphGeometry.step(points, null, forward = true)).isEqualTo(points[2])
        assertThat(Libre3GraphGeometry.step(emptyList(), null, forward = true)).isNull()
    }

    @Test
    fun aSelectionThatIsNotInTheListStartsAtTheNearestPoint() {
        val gone = Libre3GraphPoint(NOW - 21 * MINUTE, 999)
        assertThat(Libre3GraphGeometry.step(points, gone, forward = true)).isEqualTo(points[2])
        assertThat(Libre3GraphGeometry.step(points, gone, forward = false)).isEqualTo(points[0])
    }

    @Test
    fun panningBackFromLiveSetsAnEnd() {
        val window = Libre3GraphGeometry.pan(Libre3GraphWindow(Libre3GraphSpan.H3, null), 2 * HOUR, NOW, NOW - 48 * HOUR)
        assertThat(window).isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H3, NOW - 2 * HOUR))
    }

    @Test
    fun panningForwardPastNowIsLive() {
        val start = Libre3GraphWindow(Libre3GraphSpan.H3, NOW - 2 * HOUR)
        assertThat(Libre3GraphGeometry.pan(start, -3 * HOUR, NOW, NOW - 48 * HOUR))
            .isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H3, null))
    }

    @Test
    fun panningToWithinOneMinuteOfNowIsLive() {
        val start = Libre3GraphWindow(Libre3GraphSpan.H3, NOW - 2 * HOUR)
        assertThat(Libre3GraphGeometry.pan(start, -(2 * HOUR - 30_000L), NOW, NOW - 48 * HOUR).endMs).isNull()
        assertThat(Libre3GraphGeometry.pan(start, -(2 * HOUR - 2 * MINUTE), NOW, NOW - 48 * HOUR).endMs)
            .isEqualTo(NOW - 2 * MINUTE)
    }

    @Test
    fun panningStopsWhenTheOldestReadingIsAtTheLeftEdge() {
        val oldest = NOW - 10 * HOUR
        val window = Libre3GraphGeometry.pan(Libre3GraphWindow(Libre3GraphSpan.H3, null), 100 * HOUR, NOW, oldest)
        assertThat(window).isEqualTo(Libre3GraphWindow(Libre3GraphSpan.H3, oldest + 3 * HOUR))
    }

    @Test
    fun withAllReadingsInsideOneWindowThereIsNothingToScroll() {
        val window = Libre3GraphGeometry.pan(Libre3GraphWindow(Libre3GraphSpan.H12, null), 5 * HOUR, NOW, NOW - 2 * HOUR)
        assertThat(window.endMs).isNull()
    }

    @Test
    fun withoutReadingsThereIsNothingToScroll() {
        val window = Libre3GraphGeometry.pan(Libre3GraphWindow(Libre3GraphSpan.H12, null), 5 * HOUR, NOW, null)
        assertThat(window.endMs).isNull()
    }

    @Test
    fun panningKeepsTheSpan() {
        val window = Libre3GraphGeometry.pan(Libre3GraphWindow(Libre3GraphSpan.H24, null), HOUR, NOW, NOW - 100 * HOUR)
        assertThat(window.span).isEqualTo(Libre3GraphSpan.H24)
    }
}
