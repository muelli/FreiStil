// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import com.github.takahirom.roborazzi.captureRoboImage
import io.github.muelli.freistil.ui.Libre3HomeUi
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Store screenshots. Each image is written straight into the Fastlane metadata that F-Droid reads.
 * Record: ./gradlew :app:recordRoborazziUserImportDebug   Verify: ./gradlew :app:verifyRoborazziUserImportDebug
 * WP12 acceptance: fresh, stale, warm-up and error states (PLAN section 6). Written by the lead.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenshotTest {

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @Test
    fun fresh() = capture("$PHONE/1.png", HomeSamples.fresh)

    @Test
    fun warmUp() = capture("$PHONE/2.png", HomeSamples.warmup)

    @Test
    fun stale() = capture("$PHONE/3.png", HomeSamples.stale)

    @Test
    fun error() = capture("$PHONE/4.png", HomeSamples.error)

    @Test
    fun noSensor() = capture("$PHONE/5.png", HomeSamples.noSensor)

    // Desktop window and external display (D24): the wide layout.
    @Test
    @Config(qualifiers = "w1280dp-h800dp-mdpi")
    fun wideWindow() = capture("$TABLET/1.png", HomeSamples.fresh)

    private fun capture(path: String, ui: Libre3HomeUi) {
        captureRoboImage(filePath = path) { FreiStilTheme { HomeScreen(ui) } }
    }

    private companion object {
        const val IMAGES = "../fastlane/metadata/android/en-US/images"
        const val PHONE = "$IMAGES/phoneScreenshots"
        const val TABLET = "$IMAGES/tenInchScreenshots"
    }
}
