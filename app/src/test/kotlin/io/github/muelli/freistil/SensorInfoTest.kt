// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP42, rule 3). Read-only for the implementing worker.
// D105: a sensor details screen from the stored sensor record. No firmware: the store does not keep it.
// The serial below is a dummy (as in WP38), not a real sensor.
package io.github.muelli.freistil

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.ui.Libre3SensorInfo
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
class SensorInfoTest {

    @get:Rule
    val compose = createComposeRule()

    private companion object {
        const val ACTIVATED = 1_800_000_000_000L
        const val MINUTE = 60_000L
        const val SERIAL = "0AAAAAAAA"
    }

    @Before
    fun fixedZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun identity(generation: Int = 1, activatedAtMs: Long = ACTIVATED, wear: Int = 21_600) =
        Libre3SensorIdentity(
            serialNumber = SERIAL,
            bleAddress = "00:00:00:00:00:00",
            blePin = ByteArray(4),
            receiverId = 0,
            generation = generation,
            warmupMinutes = 60,
            wearDurationMinutes = wear,
            activatedAtMs = activatedAtMs,
        )

    // The screen formats times with this formatter, in the default zone and locale.
    private fun dateTime(ms: Long): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(Locale.US).withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(ms))

    @Test
    fun theInfoComesFromTheStoredRecord() {
        val info = Libre3SensorInfo.from(identity())
        assertThat(info).isEqualTo(
            Libre3SensorInfo(
                serial = SERIAL,
                plus = true,
                activatedAtMs = ACTIVATED,
                endsAtMs = ACTIVATED + 21_600 * MINUTE,
                warmupMinutes = 60,
                wearMinutes = 21_600,
            ),
        )
    }

    @Test
    fun unknownValuesAreNull() {
        val info = Libre3SensorInfo.from(identity(generation = 0, activatedAtMs = 0L, wear = 0))
        assertThat(info.plus).isFalse()
        assertThat(info.activatedAtMs).isNull()
        assertThat(info.endsAtMs).isNull()
    }

    private fun show(info: Libre3SensorInfo?, nowMs: Long = ACTIVATED + 6 * 1440 * MINUTE, onBack: () -> Unit = {}) {
        compose.setContent { FreiStilTheme { SensorInfoScreen(info, nowMs, onBack = onBack) } }
    }

    @Test
    fun theScreenShowsEveryValue() {
        show(Libre3SensorInfo.from(identity()))
        compose.onNodeWithText("Sensor details").assertIsDisplayed()
        compose.onNodeWithText("Libre 3 Plus").assertIsDisplayed()
        compose.onNodeWithText(SERIAL).assertIsDisplayed()
        compose.onNodeWithText(dateTime(ACTIVATED)).assertIsDisplayed()
        compose.onNodeWithText(dateTime(ACTIVATED + 21_600 * MINUTE)).assertIsDisplayed()
        compose.onNodeWithText("15 days").assertIsDisplayed()
        compose.onNodeWithText("60 minutes").assertIsDisplayed()
        // 15 days of wear, 6 days gone.
        compose.onNodeWithText("Sensor ends in 9 days").assertIsDisplayed()
    }

    @Test
    fun theRowLabels() {
        show(Libre3SensorInfo.from(identity()))
        for (label in listOf("Type", "Serial number", "Activated", "Ends", "Wear time", "Warm-up")) {
            compose.onNodeWithText(label).assertIsDisplayed()
        }
    }

    @Test
    fun aLibre3WithoutPlus() {
        show(Libre3SensorInfo.from(identity(generation = 0)))
        compose.onNodeWithText("Libre 3").assertIsDisplayed()
    }

    @Test
    fun unknownTimesShowUnknown() {
        show(Libre3SensorInfo.from(identity(activatedAtMs = 0L)))
        // Activated and Ends.
        compose.onAllNodesWithText("Unknown").assertCountEquals(2)
        compose.onNodeWithText("Sensor ends", substring = true).assertDoesNotExist()
    }

    @Test
    fun withoutASensor() {
        show(null)
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun backCallsBack() {
        var backs = 0
        show(null, onBack = { backs++ })
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun theHomeScreenOpensTheDetails() {
        var opened = 0
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh, onSensorInfo = { opened++ }) } }
        compose.onNodeWithContentDescription("Sensor details").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun theHomeScreenHasNoDetailsButtonWithoutASensor() {
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.noSensor) } }
        compose.onNodeWithContentDescription("Sensor details").assertDoesNotExist()
    }
}
