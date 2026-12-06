// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP36b, rule 3). Read-only for the implementing worker.
// D95: store screenshot 7, the statistics with the AGP chart. The lead records it.
package io.github.muelli.freistil.stats

import com.github.takahirom.roborazzi.captureRoboImage
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class StatsScreenshotTest {

    @Before
    fun fixedLocale() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    // A sample week: higher after meals, lower at night.
    private val median = listOf(
        112, 108, 104, 100, 98, 102, 118, 150, 168, 152, 134, 126,
        142, 170, 160, 140, 128, 124, 150, 178, 166, 146, 130, 118,
    )

    private val data = Libre3StatsData(
        lowMgdl = 70.0,
        highMgdl = 180.0,
        readingCount = 10_080,
        availableDays = 7.0,
        averageMgdl = 138.0,
        medianMgdl = 132.0,
        standardDeviationMgdl = 42.0,
        coefficientOfVariation = 30.4,
        gmiPercent = 6.61,
        tightRangePercent = 52.0,
        tir = Libre3TirBreakdown(veryLow = 0.5, low = 2.5, inRange = 76.0, high = 17.0, veryHigh = 4.0),
        hourlyPercentiles = median.mapIndexed { h, m ->
            val v = m.toDouble()
            Libre3HourlyPercentile(h, v - 38, v - 18, v, v + 22, v + 55)
        },
    )

    @Test
    fun statistics() {
        captureRoboImage(filePath = "$PHONE/7.png") {
            FreiStilTheme {
                StatsScreen(Libre3StatsRange.DAYS_7, data, Libre3GlucoseUnit.MGDL, onRange = {}, onBack = {})
            }
        }
    }

    private companion object {
        const val PHONE = "../fastlane/metadata/android/en-US/images/phoneScreenshots"
    }
}
