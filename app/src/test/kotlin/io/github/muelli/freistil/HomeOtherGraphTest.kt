// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19b, rule 3). Read-only for the implementing worker.
// D57: a muted second line shows other apps' glucose. A legend names it only when it has points.
package io.github.muelli.freistil

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.muelli.freistil.ui.Libre3GraphPoint
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeOtherGraphTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @Test
    fun theLegendNamesTheOtherLineWhenItHasPoints() {
        val ui = HomeSamples.fresh.copy(
            otherGraph = listOf(Libre3GraphPoint(HomeSamples.fresh.graphToMs - 30 * 60_000L, 260)),
        )
        compose.setContent { FreiStilTheme { HomeScreen(ui) } }
        compose.onNodeWithText("Other apps (Health Connect)").assertIsDisplayed()
    }

    @Test
    fun withoutOtherPointsThereIsNoLegend() {
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh) } }
        compose.onNodeWithText("Other apps (Health Connect)").assertDoesNotExist()
    }
}
