// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import androidx.compose.ui.Modifier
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

    // The wide layout (D24) is in DesktopScreenshotTest (D105).

    private fun capture(path: String, ui: Libre3HomeUi) {
        // WP49c1: with the bar.
        captureRoboImage(filePath = path) {
            FreiStilTheme {
                androidx.compose.foundation.layout.Column {
                    HomeScreen(ui, Modifier.weight(1f), showTopButtons = false)
                    FreiStilNavigationBar(
                        items = FreiStilDestination.entries.filter { it != FreiStilDestination.SENSOR || ui.hasSensor },
                        selected = FreiStilDestination.HOME,
                        onSelect = {},
                    )
                }
            }
        }
    }

    companion object {
        const val IMAGES = "../fastlane/metadata/android/en-US/images"
        const val PHONE = "$IMAGES/phoneScreenshots"
        const val TABLET = "$IMAGES/tenInchScreenshots"
    }
}
