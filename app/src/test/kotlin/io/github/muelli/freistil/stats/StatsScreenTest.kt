// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP32b, rule 3). Read-only for the implementing worker.
// D87: the statistics screen shows the values of one range in the user's unit.
package io.github.muelli.freistil.stats

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class StatsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val ranges = mutableListOf<Libre3StatsRange>()
    private var back = 0

    private val data = Libre3StatsData(
        lowMgdl = 70.0,
        highMgdl = 180.0,
        readingCount = 1440,
        availableDays = 1.0,
        averageMgdl = 146.0,
        medianMgdl = 120.0,
        standardDeviationMgdl = 50.0,
        coefficientOfVariation = 34.246,
        gmiPercent = 6.80232,
        tightRangePercent = 20.0,
        tir = Libre3TirBreakdown(veryLow = 2.4, low = 3.6, inRange = 71.5, high = 17.0, veryHigh = 5.5),
    )

    private fun show(data: Libre3StatsData?, unit: Libre3GlucoseUnit = Libre3GlucoseUnit.MGDL) {
        compose.setContent {
            FreiStilTheme {
                StatsScreen(
                    range = Libre3StatsRange.DAYS_7,
                    data = data,
                    unit = unit,
                    onRange = { ranges += it },
                    onBack = { back++ },
                )
            }
        }
    }

    @Test
    fun theRangesAreOfferedAndTheChosenOneIsSelected() {
        show(data)
        compose.onNodeWithText("Statistics").assertIsDisplayed()
        for (label in listOf("Today", "24 hours", "30 days", "90 days")) {
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNodeWithText("7 days").assertIsSelected()
        compose.onNodeWithText("30 days").performClick()
        assertThat(ranges).containsExactly(Libre3StatsRange.DAYS_30)
    }

    @Test
    fun theValuesAreShownInMgdl() {
        show(data)
        compose.onNodeWithText("146 mg/dL").performScrollTo().assertIsDisplayed()   // average
        compose.onNodeWithText("120 mg/dL").performScrollTo().assertIsDisplayed()   // median
        compose.onNodeWithText("50 mg/dL").performScrollTo().assertIsDisplayed()    // SD
        compose.onNodeWithText("34.2 %").performScrollTo().assertIsDisplayed()      // CV, one decimal
        compose.onNodeWithText("6.8 % (51 mmol/mol)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("72 %").performScrollTo().assertIsDisplayed()        // in range, whole percent
        compose.onNodeWithText("Range: 70 to 180 mg/dL").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1440").performScrollTo().assertIsDisplayed()        // readings
        compose.onNodeWithText("1.0").performScrollTo().assertIsDisplayed()         // days with data
    }

    @Test
    fun theValuesAreShownInMmol() {
        show(data, Libre3GlucoseUnit.MMOL)
        compose.onNodeWithText("8.1 mmol/L").performScrollTo().assertIsDisplayed()  // 146 mg/dL
        compose.onNodeWithText("Range: 3.9 to 10.0 mmol/L").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun noReadingsGiveANote() {
        show(Libre3StatsData(lowMgdl = 70.0, highMgdl = 180.0))
        compose.onNodeWithText("No readings in this time range.").assertIsDisplayed()
        compose.onNodeWithText("Average").assertDoesNotExist()
    }

    @Test
    fun backLeavesTheScreen() {
        show(data)
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(back).isEqualTo(1)
    }

    // D95 (WP36b): the AGP chart shows when the data hold hourly percentiles.
    // Median 110 + (7h mod 50); the highest p90 is 229 mg/dL (hour 7).
    private val agp = data.copy(
        hourlyPercentiles = (0..23).map { h ->
            val m = 110.0 + (h * 7 % 50)
            Libre3HourlyPercentile(h, m - 35, m - 20, m, m + 25, m + 70)
        },
    )

    @Test
    fun withHourlyPercentilesTheChartIsShown() {
        show(agp)
        compose.onNodeWithContentDescription("Glucose by time of day").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theLegendNamesTheBands() {
        show(agp)
        compose.onNodeWithText("10 to 90 %").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("25 to 75 %").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun withoutHourlyPercentilesNoChartIsShown() {
        show(data)
        compose.onNodeWithContentDescription("Glucose by time of day").assertDoesNotExist()
    }

    @Test
    fun theAxisTicksAndHoursAreLabelled() {
        // Highest 229 mg/dL: ticks 280, 220, 160, 100, 40 (Libre3AgpTest has the rule).
        show(agp)
        listOf("280", "220", "21").forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
    }

    @Test
    fun theAxisTicksUseTheChosenUnit() {
        // Highest 229 mg/dL is 12.7 mmol/L: ticks 14, 11, 8, 5, 2 mmol/L.
        show(agp, Libre3GlucoseUnit.MMOL)
        listOf("14.0", "11.0").forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
    }
}
