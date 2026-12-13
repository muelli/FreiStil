// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP46b, rule 3). Read-only for the implementing worker.
// D113: a low event starts after 15 minutes below 70 mg/dL (very low: 54 mg/dL). It ends after
// 15 minutes back at or above the level, or at a data gap of more than 15 minutes.
// Sensor active: the share of 5-minute slots of the range that have a reading.
// WP46c: the level has its own line.
package io.github.muelli.freistil.stats

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
class Libre3LowEventsTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        // 2027-01-15 12:00:00 UTC.
        const val T0 = 1_800_014_400_000L
        const val MINUTE = 60_000L
        const val LOW = 70.0
    }

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    // One point per minute from [fromMin] to [toMin], both included.
    private fun minutes(fromMin: Int, toMin: Int, mgdl: Double, step: Int = 1) =
        (fromMin..toMin step step).map { Libre3StatsPoint(T0 + it * MINUTE, mgdl) }

    private fun episode(fromMin: Int, toMin: Int) = Libre3LowEpisode(T0 + fromMin * MINUTE, T0 + toMin * MINUTE)

    private fun low(points: List<Libre3StatsPoint>, level: Double = LOW) = Libre3LowEvents.episodes(points, level)

    @Test
    fun theLevels() {
        assertThat(Libre3LowEvents.LOW_MGDL).isEqualTo(70.0)
        assertThat(Libre3LowEvents.VERY_LOW_MGDL).isEqualTo(54.0)
        assertThat(Libre3LowEvents.MIN_MINUTES).isEqualTo(15)
    }

    @Test
    fun fifteenMinutesBelowIsAnEvent() {
        val events = low(minutes(0, 14, 60.0) + minutes(15, 40, 120.0))
        assertThat(events).containsExactly(episode(0, 15))
        assertThat(events.single().minutes).isEqualTo(15)
    }

    @Test
    fun fourteenMinutesBelowIsNoEvent() {
        assertThat(low(minutes(0, 13, 60.0) + minutes(14, 40, 120.0))).isEmpty()
    }

    @Test
    fun theLevelItselfIsNotBelow() {
        assertThat(low(minutes(0, 30, 70.0))).isEmpty()
    }

    @Test
    fun aShortRiseDoesNotEndTheEvent() {
        val points = minutes(0, 20, 60.0) + minutes(21, 25, 120.0) + minutes(26, 40, 60.0) + minutes(41, 70, 120.0)
        assertThat(low(points)).containsExactly(episode(0, 41))
    }

    @Test
    fun aGapEndsTheEventAtTheLastLowPoint() {
        val points = minutes(0, 20, 60.0) + minutes(60, 80, 60.0) + minutes(81, 100, 120.0)
        assertThat(low(points)).containsExactly(episode(0, 20), episode(60, 81)).inOrder()
    }

    @Test
    fun anEventAtTheEndOfTheDataEndsAtTheLastPoint() {
        assertThat(low(minutes(0, 30, 60.0))).containsExactly(episode(0, 30))
    }

    @Test
    fun fiveMinuteHistoryCountsToo() {
        val points = minutes(0, 10, 60.0, step = 5) + minutes(15, 30, 120.0, step = 5)
        assertThat(low(points)).containsExactly(episode(0, 15))
    }

    @Test
    fun theOrderOfThePointsDoesNotMatter() {
        val points = minutes(0, 14, 60.0) + minutes(15, 40, 120.0)
        assertThat(low(points.reversed())).containsExactly(episode(0, 15))
    }

    @Test
    fun aVeryLowEventIsAlsoALowEvent() {
        val points = minutes(0, 20, 50.0) + minutes(21, 40, 65.0) + minutes(41, 60, 120.0)
        assertThat(low(points, Libre3LowEvents.LOW_MGDL)).containsExactly(episode(0, 41))
        assertThat(low(points, Libre3LowEvents.VERY_LOW_MGDL)).containsExactly(episode(0, 21))
    }

    // Sensor active.

    @Test
    fun halfTheSlotsWithReadingsIsHalfActive() {
        val points = minutes(0, 29, 120.0)
        assertThat(Libre3SensorUsage.activePercent(points, T0, T0 + 60 * MINUTE)).isEqualTo(50)
    }

    @Test
    fun oneReadingPerSlotIsFullyActive() {
        val points = minutes(0, 55, 120.0, step = 5)
        assertThat(Libre3SensorUsage.activePercent(points, T0, T0 + 60 * MINUTE)).isEqualTo(100)
    }

    @Test
    fun aReadingAtNowCountsInTheLastSlot() {
        val points = listOf(Libre3StatsPoint(T0 + 10 * MINUTE, 120.0))
        assertThat(Libre3SensorUsage.activePercent(points, T0, T0 + 10 * MINUTE)).isEqualTo(50)
    }

    @Test
    fun anEmptyRangeHasNoActiveValue() {
        assertThat(Libre3SensorUsage.activePercent(emptyList(), T0, T0)).isNull()
        assertThat(Libre3SensorUsage.activePercent(emptyList(), T0, T0 + 60 * MINUTE)).isEqualTo(0)
    }

    @Test
    fun theModelFillsTheNewValues() {
        val model = Libre3StatsModel(
            rows = { emptyList() },
            limits = { 70.0 to 180.0 },
            nowMs = { T0 },
            zone = ZoneId.of("Europe/Berlin"),
        )
        val data = model.load(Libre3StatsRange.DAYS_7)
        assertThat(data.lowEvents).isEmpty()
        assertThat(data.veryLowEvents).isEmpty()
        assertThat(data.activePercent).isEqualTo(0)
    }

    // Screen.

    private val sample = StatsSamples.week.copy(
        lowEvents = listOf(episode(0, 20), episode(100, 130)),
        veryLowEvents = listOf(episode(0, 16)),
        activePercent = 94,
    )

    private fun show(data: Libre3StatsData, unit: Libre3GlucoseUnit = Libre3GlucoseUnit.MGDL) {
        compose.setContent {
            FreiStilTheme {
                StatsScreen(Libre3StatsRange.DAYS_7, data, unit, onRange = {}, onBack = {})
            }
        }
    }

    @Test
    fun theScreenShowsTheEventsAndTheActiveShare() {
        show(sample)
        compose.onNodeWithText("Sensor active").performScrollTo()
        compose.onNodeWithText("94 %").performScrollTo()
        compose.onNodeWithText("Low events").performScrollTo()
        compose.onNodeWithText("below 70 mg/dL").performScrollTo()
        compose.onNodeWithText("2, average 25 min").performScrollTo()
        compose.onNodeWithText("Very low events").performScrollTo()
        compose.onNodeWithText("below 54 mg/dL").performScrollTo()
        compose.onNodeWithText("1, average 16 min").performScrollTo()
        compose.onNodeWithText("Recent low events").performScrollTo()
    }

    private fun lines(text: String): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithText(text).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        return layouts.single().lineCount
    }

    @Test
    fun theLevelsStayOnOneLineOnAPhone() {
        show(sample)
        for (text in listOf("Very low events", "below 70 mg/dL", "below 54 mg/dL", "1, average 16 min")) {
            compose.onNodeWithText(text).performScrollTo()
            assertThat(lines(text)).isEqualTo(1)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun theLevelsStayOnOneLineOnASmallPhone() {
        show(sample, Libre3GlucoseUnit.MMOL)
        for (text in listOf("below 3.9 mmol/L", "below 3.0 mmol/L")) {
            compose.onNodeWithText(text).performScrollTo()
            assertThat(lines(text)).isEqualTo(1)
        }
    }

    @Test
    fun theLevelsFollowTheUnit() {
        show(sample, Libre3GlucoseUnit.MMOL)
        compose.onNodeWithText("below 3.9 mmol/L").performScrollTo()
        compose.onNodeWithText("below 3.0 mmol/L").performScrollTo()
    }

    @Test
    fun noEventsShowsZero() {
        show(StatsSamples.week.copy(lowEvents = emptyList(), veryLowEvents = emptyList(), activePercent = 100))
        compose.onNodeWithText("Low events").performScrollTo()
        // One "0" per event row.
        assertThat(compose.onAllNodesWithText("0").fetchSemanticsNodes().size).isAtLeast(2)
    }

    @Test
    fun theLowEventsAreListedNewestFirst() {
        show(sample)
        val format = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(Locale.US)
            .withZone(ZoneId.of("UTC"))
        val newest = format.format(Instant.ofEpochMilli(T0 + 100 * MINUTE)) + ", 30 min"
        val oldest = format.format(Instant.ofEpochMilli(T0)) + ", 20 min"
        compose.onNodeWithText(newest).performScrollTo()
        compose.onNodeWithText(oldest).performScrollTo()
        val top = compose.onNodeWithText(newest).fetchSemanticsNode().positionInRoot.y
        val bottom = compose.onNodeWithText(oldest).fetchSemanticsNode().positionInRoot.y
        assertThat(top).isLessThan(bottom)
    }

    @Test
    fun withoutAnActiveValueTheRowIsHidden() {
        show(sample.copy(activePercent = null))
        compose.onNodeWithText("Sensor active").assertDoesNotExist()
    }

    @Test
    fun theScreenshotSampleHasEvents() {
        assertThat(StatsSamples.week.activePercent).isNotNull()
        assertThat(StatsSamples.week.lowEvents).isNotEmpty()
    }
}
