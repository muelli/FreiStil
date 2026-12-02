// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.ui

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object Libre3GlucoseFormat {
    // AndroidAPS-pr5446@1d4cb5d:core/data/src/commonMain/kotlin/app/aaps/core/data/configuration/Constants.kt:10
    const val MMOLL_TO_MGDL = 18.01559

    /** mg/dL has no decimals. mmol/L has one decimal. */
    fun format(mgdl: Int, unit: Libre3GlucoseUnit, locale: Locale): String {
        val symbols = DecimalFormatSymbols.getInstance(locale)
        return when (unit) {
            Libre3GlucoseUnit.MGDL -> DecimalFormat("0", symbols).format(mgdl)
            // AndroidAPS-pr5446@1d4cb5d:implementation/src/commonMain/kotlin/app/aaps/implementation/profile/ProfileUtilImpl.kt:94-95
            Libre3GlucoseUnit.MMOL -> DecimalFormat("0.0", symbols)
                .apply { roundingMode = RoundingMode.HALF_UP }
                .format(mgdl / MMOLL_TO_MGDL)
        }
    }

    fun label(unit: Libre3GlucoseUnit): String = when (unit) {
        Libre3GlucoseUnit.MGDL -> "mg/dL"
        Libre3GlucoseUnit.MMOL -> "mmol/L"
    }
}
