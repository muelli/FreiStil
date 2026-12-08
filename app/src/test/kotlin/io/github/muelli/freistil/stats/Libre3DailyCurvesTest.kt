// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP46a, rule 3). Read-only for the implementing worker.
// D109: the statistics show one small graph per local day of the range, newest first.
// Days without data stay in the list, so a gap is visible.
package io.github.muelli.freistil.stats

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.time.LocalDate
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
class Libre3DailyCurvesTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        // 2027-01-15 12:00:00 UTC, 13:00 in Berlin.
        const val NOW = 1_800_014_400_000L
        const val HOUR = 3_600_000L
        val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")
    }

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun point(ms: Long, mgdl: Double = 120.0) = Libre3StatsPoint(ms, mgdl)

    @Test
    fun oneDayPerLocalDateNewestFirstWithEmptyDays() {
        val points = listOf(point(NOW - 50 * HOUR), point(NOW - 2 * HOUR), point(NOW - HOUR))
        val days = Libre3GlucoseStats.dailyCurves(points, NOW - 3 * 24 * HOUR, NOW, BERLIN)
        assertThat(days.map { it.date }).containsExactly(
            LocalDate.of(2027, 1, 15),
            LocalDate.of(2027, 1, 14),
            LocalDate.of(2027, 1, 13),
            LocalDate.of(2027, 1, 12),
        ).inOrder()
        assertThat(days[0].points.map { it.timestampMs }).containsExactly(NOW - 2 * HOUR, NOW - HOUR).inOrder()
        assertThat(days[1].points).isEmpty()
        assertThat(days[2].points.map { it.timestampMs }).containsExactly(NOW - 50 * HOUR)
        assertThat(days[3].points).isEmpty()
    }

    @Test
    fun theDayBoundaryIsLocalMidnight() {
        // 23:30 and 00:30 in Berlin are 22:30 and 23:30 UTC.
        val lateEvening = 1_799_965_800_000L
        val pastMidnight = lateEvening + HOUR
        val days = Libre3GlucoseStats.dailyCurves(
            listOf(point(lateEvening), point(pastMidnight)), lateEvening - HOUR, pastMidnight, BERLIN,
        )
        assertThat(days.map { it.date }).containsExactly(LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 14)).inOrder()
        assertThat(days[0].points.single().timestampMs).isEqualTo(pastMidnight)
        assertThat(days[1].points.single().timestampMs).isEqualTo(lateEvening)
    }

    @Test
    fun eachDayKnowsItsStart() {
        val days = Libre3GlucoseStats.dailyCurves(emptyList(), NOW - HOUR, NOW, BERLIN)
        assertThat(days.single().startMs).isEqualTo(
            LocalDate.of(2027, 1, 15).atStartOfDay(BERLIN).toInstant().toEpochMilli(),
        )
    }

    @Test
    fun theModelFillsTheDays() {
        val model = Libre3StatsModel(
            rows = { emptyList() },
            limits = { 70.0 to 180.0 },
            nowMs = { NOW },
            zone = BERLIN,
        )
        assertThat(model.load(Libre3StatsRange.DAYS_7).days).hasSize(8)
        assertThat(model.load(Libre3StatsRange.TODAY).days).hasSize(1)
    }

    @Test
    fun theScreenShowsADailyGraphSection() {
        val days = listOf(
            Libre3StatsDay(LocalDate.of(2027, 1, 15), 0L, listOf(point(NOW))),
            Libre3StatsDay(LocalDate.of(2027, 1, 14), 0L, emptyList()),
        )
        compose.setContent {
            FreiStilTheme {
                StatsScreen(
                    Libre3StatsRange.DAYS_7, StatsSamples.week.copy(days = days), Libre3GlucoseUnit.MGDL,
                    onRange = {}, onBack = {},
                )
            }
        }
        val label = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.US)
        compose.onNodeWithText("Daily graphs").performScrollTo()
        compose.onNodeWithText(label.format(LocalDate.of(2027, 1, 15))).performScrollTo()
        compose.onNodeWithText(label.format(LocalDate.of(2027, 1, 14))).performScrollTo()
        compose.onNodeWithText("No data").performScrollTo()
    }

    @Test
    fun withoutDaysTheSectionIsHidden() {
        compose.setContent {
            FreiStilTheme {
                StatsScreen(
                    Libre3StatsRange.DAYS_7, StatsSamples.week.copy(days = emptyList()), Libre3GlucoseUnit.MGDL,
                    onRange = {}, onBack = {},
                )
            }
        }
        compose.onNodeWithText("Daily graphs").assertDoesNotExist()
    }
}
