// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP41, rule 3). Read-only for the implementing worker.
// D105: the store's tablet screenshot shows the desktop window, home and statistics side by side.
// The lead records it.
package io.github.muelli.freistil

import com.github.takahirom.roborazzi.captureRoboImage
import io.github.muelli.freistil.stats.Libre3StatsRange
import io.github.muelli.freistil.stats.StatsSamples
import io.github.muelli.freistil.stats.StatsScreen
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
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-mdpi")
class DesktopScreenshotTest {

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @Test
    fun desktopWindow() {
        captureRoboImage(filePath = "${HomeScreenshotTest.TABLET}/1.png") {
            // WP49c1: with the rail.
            FreiStilTheme {
                androidx.compose.foundation.layout.Row {
                    FreiStilNavigationRail(
                        items = FreiStilDestination.entries.toList(),
                        selected = FreiStilDestination.HOME,
                        onSelect = {},
                        expanded = true,
                    )
                    TwoPane(
                        start = { HomeScreen(HomeSamples.fresh, it, showTopButtons = false) },
                        end = {
                            StatsScreen(
                                Libre3StatsRange.DAYS_7, StatsSamples.week, Libre3GlucoseUnit.MGDL,
                                onRange = {}, onBack = {}, modifier = it, showBack = false,
                            )
                        },
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
