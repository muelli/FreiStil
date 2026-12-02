// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP18, rule 3). Read-only for the implementing worker.
// D56: the widget shows the value, the unit, the same five arrows as the app, and the reading time.
// The value and arrow follow the app rules (hidden when stale, during warm-up, without a sensor);
// the time always shows, so an old value is visible even when a redraw comes late.
package io.github.muelli.freistil.widget

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3WarmupState
import io.github.muelli.freistil.protocol.Libre3WarmupState.Phase
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import io.github.muelli.freistil.store.readings.Libre3DisplayReading
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3HomeStateMapper
import java.util.Locale
import java.util.TimeZone
import org.junit.Test

class Libre3WidgetMapperTest {

    private companion object {
        // 2027-01-15 12:00:00 UTC.
        const val NOW = 1_800_014_400_000L
        const val MINUTE = 60_000L
        val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    }

    private fun widget(
        newest: Libre3DisplayReading?,
        warmup: Libre3WarmupState = Libre3WarmupState(Phase.READY),
        hasSensor: Boolean = true,
        unit: Libre3GlucoseUnit = Libre3GlucoseUnit.MGDL,
    ): Libre3WidgetUi {
        val home = Libre3HomeStateMapper.map(hasSensor, warmup, newest, emptyList(), NOW, unit, Locale.US)
        return Libre3WidgetMapper.map(home, newest?.timestampMs, NOW, Locale.US, UTC)
    }

    @Test
    fun aFreshReadingShowsValueArrowAndTime() {
        val ui = widget(Libre3DisplayReading(NOW - 2 * MINUTE, 123, "SingleUp"))
        assertThat(ui).isEqualTo(Libre3WidgetUi(true, "123", "mg/dL", Libre3Trend.RISING, "11:58"))
    }

    @Test
    fun theUnitFollowsTheSettings() {
        val ui = widget(Libre3DisplayReading(NOW - 2 * MINUTE, 123, "Flat"), unit = Libre3GlucoseUnit.MMOL)
        assertThat(ui.value).isEqualTo("6.8")
        assertThat(ui.unit).isEqualTo("mmol/L")
    }

    @Test
    fun aStaleReadingHidesValueAndArrowButKeepsTheTime() {
        val ui = widget(Libre3DisplayReading(NOW - 6 * MINUTE, 123, "SingleUp"))
        assertThat(ui.value).isNull()
        assertThat(ui.trend).isNull()
        assertThat(ui.timeText).isEqualTo("11:54")
    }

    @Test
    fun duringWarmUpTheValueIsHidden() {
        val ui = widget(Libre3DisplayReading(NOW - MINUTE, 123, "Flat"), warmup = Libre3WarmupState(Phase.WARMING))
        assertThat(ui.value).isNull()
        assertThat(ui.trend).isNull()
    }

    @Test
    fun aReadingFromAnotherDayShowsTheDateToo() {
        val ui = widget(Libre3DisplayReading(NOW - 20 * 60 * MINUTE, 123, "Flat"))
        assertThat(ui.timeText).isEqualTo("Jan 14 16:00")
    }

    @Test
    fun withoutAReadingThereIsNoTime() {
        val ui = widget(null)
        assertThat(ui).isEqualTo(Libre3WidgetUi(true, null, "mg/dL", null, null))
    }

    @Test
    fun withoutASensorNothingIsShown() {
        val ui = widget(null, hasSensor = false)
        assertThat(ui.hasSensor).isFalse()
        assertThat(ui.value).isNull()
        assertThat(ui.timeText).isNull()
    }

    @Test
    fun theValueHidesSixMinutesAfterTheReading() {
        assertThat(Libre3WidgetMapper.hideAtMs(NOW - 2 * MINUTE, NOW))
            .isEqualTo(NOW - 2 * MINUTE + Libre3HomeStateMapper.STALE_AFTER_MS)
    }

    @Test
    fun aHiddenOrMissingValueNeedsNoTimedRedraw() {
        assertThat(Libre3WidgetMapper.hideAtMs(NOW - 6 * MINUTE, NOW)).isNull()
        assertThat(Libre3WidgetMapper.hideAtMs(null, NOW)).isNull()
    }
}
