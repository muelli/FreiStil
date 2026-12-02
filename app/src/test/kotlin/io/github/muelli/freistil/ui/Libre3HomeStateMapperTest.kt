// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12b and WP12h, rule 3). Read-only for the implementing worker.
// Rules: the number is hidden 6 minutes after the newest reading (PLAN WP12) and during warm-up;
// mg/dL with no decimals, mmol/L with one decimal; factor 18.01559 from
// AndroidAPS-pr5446@1d4cb5d:core/data/src/commonMain/kotlin/app/aaps/core/data/configuration/Constants.kt:10-11.
package io.github.muelli.freistil.ui

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import java.util.Locale
import org.junit.Test

class Libre3HomeStateMapperTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
    }

    private val ready = Libre3WarmupState(Phase.READY)

    private fun reading(ageMs: Long, mgdl: Int = 123, trend: String? = "Flat") =
        Libre3DisplayReading(NOW - ageMs, mgdl, trend)

    private fun map(
        newest: Libre3DisplayReading?,
        warmup: Libre3WarmupState = ready,
        history: List<Libre3DisplayReading> = listOfNotNull(newest),
        unit: Libre3GlucoseUnit = Libre3GlucoseUnit.MGDL,
        hasSensor: Boolean = true,
    ) = Libre3HomeStateMapper.map(hasSensor, warmup, newest, history, NOW, unit, Locale.US)

    @Test
    fun theConstantsAreTheAgreedOnes() {
        assertThat(Libre3HomeStateMapper.STALE_AFTER_MS).isEqualTo(6 * MINUTE)
        assertThat(Libre3HomeStateMapper.GRAPH_SPAN_MS).isEqualTo(12 * 60 * MINUTE)
        assertThat(Libre3GlucoseFormat.MMOLL_TO_MGDL).isEqualTo(18.01559)
    }

    @Test
    fun aFreshReadingShowsItsNumberTrendAndAge() {
        val ui = map(reading(2 * MINUTE + 30_000L, mgdl = 123, trend = "SingleUp"))
        assertThat(ui.value).isEqualTo("123")
        assertThat(ui.trend).isEqualTo(Libre3Trend.RISING)
        assertThat(ui.ageMinutes).isEqualTo(2)
        assertThat(ui.stale).isFalse()
        assertThat(ui.phase).isEqualTo(Phase.READY)
    }

    @Test
    fun theNumberIsStillShownJustBeforeSixMinutes() {
        val ui = map(reading(6 * MINUTE - 1))
        assertThat(ui.value).isEqualTo("123")
        assertThat(ui.stale).isFalse()
    }

    @Test
    fun theNumberAndTrendAreHiddenAfterSixMinutes() {
        val ui = map(reading(6 * MINUTE))
        assertThat(ui.value).isNull()
        assertThat(ui.trend).isNull()
        assertThat(ui.stale).isTrue()
        assertThat(ui.ageMinutes).isEqualTo(6)
    }

    @Test
    fun withoutAnyReadingThereIsNoNumberAndNoAge() {
        val ui = map(null)
        assertThat(ui.value).isNull()
        assertThat(ui.ageMinutes).isNull()
        assertThat(ui.stale).isTrue()
    }

    @Test
    fun aReadingFromTheFutureHasAgeZero() {
        val ui = map(reading(-3 * MINUTE))
        assertThat(ui.ageMinutes).isEqualTo(0)
        assertThat(ui.value).isEqualTo("123")
    }

    @Test
    fun noTrendNameGivesNoArrow() {
        assertThat(map(reading(MINUTE, trend = null)).trend).isNull()
        assertThat(map(reading(MINUTE, trend = "NONE")).trend).isNull()
        assertThat(map(reading(MINUTE, trend = "nonsense")).trend).isNull()
    }

    @Test
    fun everyArrowNameOfTheProtocolMapsBack() {
        assertThat(map(reading(MINUTE, trend = "DoubleDown")).trend).isEqualTo(Libre3Trend.FALLING_QUICKLY)
        assertThat(map(reading(MINUTE, trend = "SingleDown")).trend).isEqualTo(Libre3Trend.FALLING)
        assertThat(map(reading(MINUTE, trend = "Flat")).trend).isEqualTo(Libre3Trend.STABLE)
        assertThat(map(reading(MINUTE, trend = "SingleUp")).trend).isEqualTo(Libre3Trend.RISING)
        assertThat(map(reading(MINUTE, trend = "DoubleUp")).trend).isEqualTo(Libre3Trend.RISING_QUICKLY)
    }

    @Test
    fun duringWarmUpNoNumberIsShownAndTheMinutesLeftAreRoundedUp() {
        val warming = Libre3WarmupState(Phase.WARMING, remainingMs = 41 * MINUTE + 1)
        val ui = map(reading(MINUTE), warmup = warming)
        assertThat(ui.value).isNull()
        assertThat(ui.trend).isNull()
        assertThat(ui.warmupRemainingMinutes).isEqualTo(42)
        assertThat(ui.phase).isEqualTo(Phase.WARMING)
    }

    @Test
    fun warmUpWithoutAKnownRestGivesNoMinutes() {
        val ui = map(null, warmup = Libre3WarmupState(Phase.WARMING))
        assertThat(ui.warmupRemainingMinutes).isNull()
    }

    @Test
    fun outsideWarmUpNoMinutesLeftAreGiven() {
        val ui = map(reading(MINUTE), warmup = Libre3WarmupState(Phase.READY, remainingMs = 5 * MINUTE))
        assertThat(ui.warmupRemainingMinutes).isNull()
    }

    @Test
    fun aFailedLinkStillShowsAFreshNumber() {
        val ui = map(reading(MINUTE), warmup = Libre3WarmupState(Phase.FAILED, message = "x"))
        assertThat(ui.phase).isEqualTo(Phase.FAILED)
        assertThat(ui.value).isEqualTo("123")
    }

    @Test
    fun withoutASensorNothingIsShown() {
        val ui = map(reading(MINUTE), hasSensor = false)
        assertThat(ui.hasSensor).isFalse()
        assertThat(ui.value).isNull()
        assertThat(ui.graph).isEmpty()
    }

    @Test
    fun theGraphHoldsTheLastTwelveHoursOldestFirst() {
        val history = listOf(
            reading(13 * 60 * MINUTE, mgdl = 90),
            reading(12 * 60 * MINUTE, mgdl = 100),
            reading(60 * MINUTE, mgdl = 110),
            reading(MINUTE, mgdl = 120),
        )
        val ui = map(history.last(), history = history)
        assertThat(ui.graph.map { it.glucoseMgdl }).containsExactly(100, 110, 120).inOrder()
        assertThat(ui.graphFromMs).isEqualTo(NOW - 12 * 60 * MINUTE)
        assertThat(ui.graphToMs).isEqualTo(NOW)
    }

    @Test
    fun theGraphKeepsStaleReadings() {
        val old = reading(30 * MINUTE, mgdl = 150)
        val ui = map(old)
        assertThat(ui.value).isNull()
        assertThat(ui.graph).containsExactly(Libre3GraphPoint(NOW - 30 * MINUTE, 150))
    }

    @Test
    fun mmolHasOneDecimal() {
        val ui = map(reading(MINUTE, mgdl = 123), unit = Libre3GlucoseUnit.MMOL)
        assertThat(ui.value).isEqualTo("6.8")
        assertThat(ui.unit).isEqualTo(Libre3GlucoseUnit.MMOL)
    }

    @Test
    fun formatUsesTheLocaleDecimalSign() {
        assertThat(Libre3GlucoseFormat.format(123, Libre3GlucoseUnit.MMOL, Locale.GERMANY)).isEqualTo("6,8")
        assertThat(Libre3GlucoseFormat.format(123, Libre3GlucoseUnit.MMOL, Locale.US)).isEqualTo("6.8")
    }

    @Test
    fun formatRoundsToTheNearestTenth() {
        // 99 -> 5.495, 100 -> 5.551, 41 -> 2.276, 40 -> 2.220 mmol/L.
        assertThat(Libre3GlucoseFormat.format(99, Libre3GlucoseUnit.MMOL, Locale.US)).isEqualTo("5.5")
        assertThat(Libre3GlucoseFormat.format(100, Libre3GlucoseUnit.MMOL, Locale.US)).isEqualTo("5.6")
        assertThat(Libre3GlucoseFormat.format(41, Libre3GlucoseUnit.MMOL, Locale.US)).isEqualTo("2.3")
        assertThat(Libre3GlucoseFormat.format(40, Libre3GlucoseUnit.MMOL, Locale.US)).isEqualTo("2.2")
    }

    @Test
    fun mgdlHasNoDecimalsAndNoGrouping() {
        assertThat(Libre3GlucoseFormat.format(123, Libre3GlucoseUnit.MGDL, Locale.US)).isEqualTo("123")
        assertThat(Libre3GlucoseFormat.format(1234, Libre3GlucoseUnit.MGDL, Locale.US)).isEqualTo("1234")
    }

    @Test
    fun theUnitLabelIsFixed() {
        assertThat(Libre3GlucoseFormat.label(Libre3GlucoseUnit.MGDL)).isEqualTo("mg/dL")
        assertThat(Libre3GlucoseFormat.label(Libre3GlucoseUnit.MMOL)).isEqualTo("mmol/L")
    }

    @Test
    fun aLiveWindowEndsNow() {
        val ui = Libre3HomeStateMapper.map(
            true, ready, reading(MINUTE), listOf(reading(MINUTE)), NOW, Libre3GlucoseUnit.MGDL, Locale.US,
            Libre3GraphWindow(Libre3GraphSpan.H3, null), oldestMs = NOW - 5 * 60 * MINUTE,
        )
        assertThat(ui.graphToMs).isEqualTo(NOW)
        assertThat(ui.graphFromMs).isEqualTo(NOW - 3 * 60 * MINUTE)
        assertThat(ui.graphLive).isTrue()
        assertThat(ui.graphSpan).isEqualTo(Libre3GraphSpan.H3)
        assertThat(ui.oldestMs).isEqualTo(NOW - 5 * 60 * MINUTE)
    }

    @Test
    fun aScrolledWindowShowsItsOwnRangeAndKeepsTheCurrentValue() {
        val end = NOW - 10 * 60 * MINUTE
        val history = listOf(
            reading(17 * 60 * MINUTE, mgdl = 90),
            reading(14 * 60 * MINUTE, mgdl = 100),
            reading(11 * 60 * MINUTE, mgdl = 110),
            reading(9 * 60 * MINUTE, mgdl = 120),
        )
        val ui = Libre3HomeStateMapper.map(
            true, ready, reading(MINUTE, mgdl = 150), history, NOW, Libre3GlucoseUnit.MGDL, Locale.US,
            Libre3GraphWindow(Libre3GraphSpan.H6, end),
        )
        assertThat(ui.graphToMs).isEqualTo(end)
        assertThat(ui.nowMs).isEqualTo(NOW)
        assertThat(ui.graphFromMs).isEqualTo(end - 6 * 60 * MINUTE)
        assertThat(ui.graph.map { it.glucoseMgdl }).containsExactly(100, 110).inOrder()
        assertThat(ui.graphLive).isFalse()
        assertThat(ui.value).isEqualTo("150")
    }

    @Test
    fun aWindowEndInTheFutureEndsNow() {
        val ui = Libre3HomeStateMapper.map(
            true, ready, null, emptyList(), NOW, Libre3GlucoseUnit.MGDL, Locale.US,
            Libre3GraphWindow(Libre3GraphSpan.H12, NOW + 60 * MINUTE),
        )
        assertThat(ui.graphToMs).isEqualTo(NOW)
    }

    @Test
    fun theDefaultWindowIsLiveTwelveHours() {
        val ui = map(reading(MINUTE))
        assertThat(ui.graphSpan).isEqualTo(Libre3GraphSpan.H12)
        assertThat(ui.graphLive).isTrue()
    }

    @Test
    fun theSpansAreTheAgreedOnes() {
        assertThat(Libre3GraphSpan.entries.map { it.ms / (60 * MINUTE) }).containsExactly(3L, 6L, 12L, 24L).inOrder()
    }
}
