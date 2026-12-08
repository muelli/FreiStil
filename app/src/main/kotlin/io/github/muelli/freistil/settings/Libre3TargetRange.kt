// SPDX-License-Identifier: AGPL-3.0-or-later
// The target range of D106. It is apart from the alarm limits. The statistics and the home graph use it.
package io.github.muelli.freistil.settings

/** The glucose range the user aims for, in mg/dL. Default: 70 to 180 (D106). */
data class Libre3TargetRange(val lowMgdl: Int = 70, val highMgdl: Int = 180) {

    /** True when both values are in their ranges and low is below high. */
    val isValid: Boolean
        get() = lowMgdl in LOW_RANGE && highMgdl in HIGH_RANGE && lowMgdl < highMgdl

    companion object {
        val LOW_RANGE = 54..150
        val HIGH_RANGE = 100..400
    }
}
