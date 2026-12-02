// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12g and WP12h, rule 3). Read-only for the implementing worker.
// The activity starts the sensor service only with a stored sensor and all runtime permissions;
// with a stored sensor the home screen reads the store.
package io.github.muelli.freistil

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.Libre3CgmDriver
import io.github.muelli.freistil.service.Libre3SensorService
import io.github.muelli.freistil.service.Libre3ServiceGraph
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MainActivityStartTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()
    private var address: String? = null
    private val saved = Libre3SensorService.graph

    @Before
    fun installGraph() {
        Libre3SensorService.graph = object : Libre3ServiceGraph {
            override fun driver(context: Context): Libre3CgmDriver = error("not used")
            override fun storedSensorAddress(context: Context): String? = address
        }
    }

    @After
    fun restoreGraph() {
        Libre3SensorService.graph = saved
    }

    private fun grantAll() = shadowOf(app).grantPermissions(*Libre3Permissions.required().toTypedArray())

    private fun startedService(): String? = shadowOf(app).nextStartedService?.component?.className

    @Test
    fun aStoredSensorWithAllPermissionsStartsTheService() {
        address = "AA:BB:CC:DD:EE:FF"
        grantAll()
        ActivityScenario.launch(MainActivity::class.java).use {
            assertThat(startedService()).isEqualTo(Libre3SensorService::class.java.name)
        }
    }

    @Test
    fun withoutAStoredSensorNoServiceStarts() {
        grantAll()
        ActivityScenario.launch(MainActivity::class.java).use {
            assertThat(startedService()).isNull()
        }
    }

    @Test
    fun withoutThePermissionsNoServiceStarts() {
        address = "AA:BB:CC:DD:EE:FF"
        ActivityScenario.launch(MainActivity::class.java).use {
            assertThat(startedService()).isNull()
        }
    }

    @Test
    fun withAStoredSensorTheHomeScreenShowsTheEmptyStore() {
        address = "AA:BB:CC:DD:EE:FF"
        grantAll()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodesWithText("No reading yet").fetchSemanticsNodes().isNotEmpty() }
            assertThat(compose.onAllNodesWithText("No current value").fetchSemanticsNodes()).isNotEmpty()
        }
    }

    @Test
    fun aChosenSpanIsKeptAfterTheStoreIsReadAgain() {
        address = "AA:BB:CC:DD:EE:FF"
        grantAll()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodesWithText("No reading yet").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("6 h").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("6 h").assertIsSelected()
        }
    }
}
