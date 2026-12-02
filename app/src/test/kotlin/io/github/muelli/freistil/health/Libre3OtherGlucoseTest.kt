// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19b, rule 3). Read-only for the implementing worker.
// D57: the graph shows glucose that other apps wrote to Health Connect. This app's own records
// are left out by package name. Nothing is read while the setting is off or without permission;
// a failure gives no points. A read is reused for up to 60 s while it still covers the window.
package io.github.muelli.freistil.health

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.ui.Libre3GraphPoint
import org.junit.Test

class Libre3OtherGlucoseTest {

    private companion object {
        const val OWN = "io.github.muelli.freistil"
        const val OTHER = "com.example.cgm"
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }

    private class FakeReader : Libre3HealthReader {
        var readable = true
        var fail = false
        val records = mutableListOf<Libre3OtherReading>()
        val asked = mutableListOf<Pair<Long, Long>>()
        override fun canRead() = readable
        override fun read(fromMs: Long, toMs: Long): List<Libre3OtherReading> {
            asked += fromMs to toMs
            if (fail) error("quota")
            return records.filter { it.timeMs in fromMs..toMs }
        }
    }

    private class FakeSettings(
        override var enabled: Boolean = false,
        override var needsFullSync: Boolean = false,
        override var showOthers: Boolean = true,
    ) : Libre3HealthSettings

    private val reader = FakeReader()
    private val settings = FakeSettings()
    private val others = Libre3OtherGlucose(reader, settings, OWN)

    @Test
    fun otherAppsAreShownAndThisAppIsLeftOut() {
        reader.records += Libre3OtherReading(OTHER, NOW - 10 * MINUTE, 131.6)
        reader.records += Libre3OtherReading(OWN, NOW - 9 * MINUTE, 140.0)
        reader.records += Libre3OtherReading(OTHER, NOW - 20 * MINUTE, 120.4)
        assertThat(others.between(NOW - HOUR, NOW, NOW)).containsExactly(
            Libre3GraphPoint(NOW - 20 * MINUTE, 120),
            Libre3GraphPoint(NOW - 10 * MINUTE, 132),
        ).inOrder()
        assertThat(reader.asked).containsExactly(NOW - HOUR to NOW)
    }

    @Test
    fun nothingIsReadWhileTheSettingIsOff() {
        settings.showOthers = false
        reader.records += Libre3OtherReading(OTHER, NOW - MINUTE, 131.0)
        assertThat(others.between(NOW - HOUR, NOW, NOW)).isEmpty()
        assertThat(reader.asked).isEmpty()
    }

    @Test
    fun nothingIsReadWithoutThePermission() {
        reader.readable = false
        assertThat(others.between(NOW - HOUR, NOW, NOW)).isEmpty()
        assertThat(reader.asked).isEmpty()
    }

    @Test
    fun aFailedReadGivesNoPointsAndDoesNotThrow() {
        reader.fail = true
        assertThat(others.between(NOW - HOUR, NOW, NOW)).isEmpty()
    }

    @Test
    fun aRecentReadIsReusedForALiveWindowThatMovedOn() {
        reader.records += Libre3OtherReading(OTHER, NOW - 10 * MINUTE, 131.0)
        others.between(NOW - HOUR, NOW, NOW)
        val later = NOW + 15_000L
        assertThat(others.between(later - HOUR, later, later))
            .containsExactly(Libre3GraphPoint(NOW - 10 * MINUTE, 131))
        assertThat(reader.asked).hasSize(1)
    }

    @Test
    fun aReadOlderThanSixtySecondsIsRepeated() {
        others.between(NOW - HOUR, NOW, NOW)
        val later = NOW + 60_000L
        others.between(later - HOUR, later, later)
        assertThat(reader.asked).containsExactly(NOW - HOUR to NOW, later - HOUR to later).inOrder()
    }

    @Test
    fun aWindowOutsideTheLastReadIsReadAgain() {
        others.between(NOW - HOUR, NOW, NOW)
        others.between(NOW - 3 * HOUR, NOW - 2 * HOUR, NOW + 1_000L)
        assertThat(reader.asked).containsExactly(NOW - HOUR to NOW, NOW - 3 * HOUR to NOW - 2 * HOUR).inOrder()
    }

    @Test
    fun turningTheSettingOnAgainReadsFresh() {
        others.between(NOW - HOUR, NOW, NOW)
        settings.showOthers = false
        others.between(NOW - HOUR, NOW, NOW + 1_000L)
        settings.showOthers = true
        others.between(NOW - HOUR, NOW, NOW + 2_000L)
        assertThat(reader.asked).hasSize(2)
    }

    @Test
    fun theReuseTimeIsTheAgreedOne() {
        assertThat(Libre3OtherGlucose.MAX_AGE_MS).isEqualTo(60_000L)
    }
}
