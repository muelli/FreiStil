// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29b, rule 3). Read-only for the implementing worker.
// Limits for the alarm settings (D79) and the parse of a threshold typed in the user's unit.
package io.github.muelli.freistil.alarm

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Test

class Libre3AlarmLimitsTest {

    private val base = Libre3AlarmConfig()

    @Test
    fun theDefaultsAreValid() {
        assertThat(Libre3AlarmLimits.isValid(base)).isTrue()
    }

    @Test
    fun theRangesAreTheChosenOnes() {
        assertThat(Libre3AlarmLimits.URGENT_LOW_RANGE).isEqualTo(40..70)
        assertThat(Libre3AlarmLimits.LOW_RANGE).isEqualTo(55..120)
        assertThat(Libre3AlarmLimits.HIGH_RANGE).isEqualTo(120..400)
        assertThat(Libre3AlarmLimits.SIGNAL_LOSS_RANGE).isEqualTo(10..60)
    }

    @Test
    fun valuesOutsideTheRangesAreRefused() {
        assertThat(Libre3AlarmLimits.isValid(base.copy(urgentLowMgdl = 39))).isFalse()
        assertThat(Libre3AlarmLimits.isValid(base.copy(urgentLowMgdl = 40))).isTrue()
        assertThat(Libre3AlarmLimits.isValid(base.copy(highMgdl = 401))).isFalse()
        assertThat(Libre3AlarmLimits.isValid(base.copy(highMgdl = 400))).isTrue()
        assertThat(Libre3AlarmLimits.isValid(base.copy(lowMgdl = 121))).isFalse()
        assertThat(Libre3AlarmLimits.isValid(base.copy(signalLossMinutes = 9))).isFalse()
        assertThat(Libre3AlarmLimits.isValid(base.copy(signalLossMinutes = 61))).isFalse()
    }

    @Test
    fun urgentLowMustBeBelowLowAndLowBelowHigh() {
        assertThat(Libre3AlarmLimits.isValid(base.copy(urgentLowMgdl = 60, lowMgdl = 60))).isFalse()
        assertThat(Libre3AlarmLimits.isValid(base.copy(lowMgdl = 120, highMgdl = 120))).isFalse()
        assertThat(Libre3AlarmLimits.isValid(base.copy(urgentLowMgdl = 59, lowMgdl = 60))).isTrue()
    }

    @Test
    fun mgdlTextIsAWholeNumber() {
        assertThat(Libre3AlarmLimits.parseMgdl("70", Libre3GlucoseUnit.MGDL)).isEqualTo(70)
        assertThat(Libre3AlarmLimits.parseMgdl(" 181 ", Libre3GlucoseUnit.MGDL)).isEqualTo(181)
        assertThat(Libre3AlarmLimits.parseMgdl("7.0", Libre3GlucoseUnit.MGDL)).isNull()
        assertThat(Libre3AlarmLimits.parseMgdl("abc", Libre3GlucoseUnit.MGDL)).isNull()
        assertThat(Libre3AlarmLimits.parseMgdl("", Libre3GlucoseUnit.MGDL)).isNull()
    }

    @Test
    fun mmolTextHasAtMostOneDecimalWithPointOrComma() {
        // Rounded half up after the multiply by 18.01559.
        assertThat(Libre3AlarmLimits.parseMgdl("3.9", Libre3GlucoseUnit.MMOL)).isEqualTo(70)
        assertThat(Libre3AlarmLimits.parseMgdl("10,0", Libre3GlucoseUnit.MMOL)).isEqualTo(180)
        assertThat(Libre3AlarmLimits.parseMgdl("3", Libre3GlucoseUnit.MMOL)).isEqualTo(54)
        assertThat(Libre3AlarmLimits.parseMgdl("3.12", Libre3GlucoseUnit.MMOL)).isNull()
        assertThat(Libre3AlarmLimits.parseMgdl("3.", Libre3GlucoseUnit.MMOL)).isNull()
        assertThat(Libre3AlarmLimits.parseMgdl("-3.9", Libre3GlucoseUnit.MMOL)).isNull()
    }
}
