// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Store screenshots. Each image is written straight into the Fastlane metadata that F-Droid reads.
 * Record: ./gradlew :app:recordRoborazziUserImportDebug   Verify: ./gradlew :app:verifyRoborazziUserImportDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenshotTest {
    @Test
    fun noSensor() {
        captureRoboImage(filePath = "$SCREENSHOTS/1_no_sensor.png") { HomeScreen() }
    }

    private companion object {
        const val SCREENSHOTS = "../fastlane/metadata/android/en-US/images/phoneScreenshots"
    }
}
