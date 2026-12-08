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

    @Test
    fun statistics() {
        captureRoboImage(filePath = "$PHONE/7.png") {
            FreiStilTheme {
                StatsScreen(Libre3StatsRange.DAYS_7, StatsSamples.week, Libre3GlucoseUnit.MGDL, onRange = {}, onBack = {})
            }
        }
    }

    private companion object {
        const val PHONE = "../fastlane/metadata/android/en-US/images/phoneScreenshots"
    }
}
