// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP50, rule 3). Read-only for the implementing worker.
// D121: a long press on the app icon offers Scan sensor, Statistics and Logbook (dynamic shortcuts).
package io.github.muelli.freistil

import android.content.Intent
import android.content.pm.ShortcutManager
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

private val app get() = RuntimeEnvironment.getApplication()

private fun shortcutIntent(action: String) =
    Intent(action).setClassName(app, MainActivity::class.java.name)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LauncherShortcutsTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    private fun shortcuts() =
        app.getSystemService(ShortcutManager::class.java).dynamicShortcuts.sortedBy { it.rank }

    @Test
    fun theAppPublishesThreeShortcuts() {
        // The app sets them off the main thread.
        compose.waitUntil(timeoutMillis = 10_000) { shortcuts().isNotEmpty() }
        val list = shortcuts()
        assertThat(list.map { it.id }).containsExactly("scan", "statistics", "logbook").inOrder()
        assertThat(list.map { it.shortLabel.toString() })
            .containsExactly("Scan sensor", "Statistics", "Logbook").inOrder()
        assertThat(list.map { it.intent!!.action }).containsExactly(
            Libre3LauncherShortcuts.ACTION_SCAN,
            Libre3LauncherShortcuts.ACTION_STATISTICS,
            Libre3LauncherShortcuts.ACTION_LOGBOOK,
        ).inOrder()
        for (shortcut in list) {
            assertThat(shortcut.intent!!.component!!.className).isEqualTo(MainActivity::class.java.name)
            // A running app comes to the front. It does not start a second copy.
            assertThat(shortcut.intent!!.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP).isNotEqualTo(0)
            assertThat(shortcut.intent!!.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP).isNotEqualTo(0)
        }
    }

    @Test
    fun eachShortcutHasAnAdaptiveIconWithAMonochromeLayer() {
        for (id in listOf(R.drawable.ic_shortcut_scan, R.drawable.ic_shortcut_statistics, R.drawable.ic_shortcut_logbook)) {
            val icon = app.getDrawable(id)
            assertThat(icon).isInstanceOf(AdaptiveIconDrawable::class.java)
            assertThat((icon as AdaptiveIconDrawable).monochrome).isNotNull()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LauncherShortcutsRunningAppTest {

    private val compose = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    // It pauses and resumes for onNewIntent.
    private lateinit var controller: ActivityController<MainActivity>

    @Before
    fun start() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitForText("No sensor connected")
    }

    @After
    fun stop() {
        controller.pause().stop().destroy()
    }

    private fun waitForText(text: String) =
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun navItem(label: String) = compose.onNode(
        hasText(label) and hasClickAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected),
    )

    private fun deliver(action: String) {
        controller.newIntent(shortcutIntent(action))
        compose.waitForIdle()
    }

    @Test
    fun theLogbookShortcutOpensTheLogbook() {
        deliver(Libre3LauncherShortcuts.ACTION_LOGBOOK)
        waitForText("No notes yet")
        navItem("Logbook").assertIsSelected()
    }

    @Test
    fun theStatisticsShortcutOpensTheStatistics() {
        deliver(Libre3LauncherShortcuts.ACTION_STATISTICS)
        waitForText("7 days")
        navItem("Statistics").assertIsSelected()
    }

    @Test
    fun theScanShortcutOpensTheScanScreen() {
        deliver(Libre3LauncherShortcuts.ACTION_SCAN)
        waitForText("A new sensor starts its wear time at the first scan.")
    }

    @Test
    fun anUnknownActionLeavesTheHomeScreen() {
        deliver("io.github.muelli.freistil.action.UNKNOWN")
        compose.waitForIdle()
        navItem("Home").assertIsSelected()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LauncherShortcutsColdStartTest {

    private val compose = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    @Test
    fun aColdStartFromTheStatisticsShortcutOpensTheStatistics() {
        ActivityScenario.launch<MainActivity>(shortcutIntent(Libre3LauncherShortcuts.ACTION_STATISTICS)).use {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodes(hasText("7 days")).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Test
    fun aColdStartFromTheLogbookShortcutOpensTheLogbook() {
        ActivityScenario.launch<MainActivity>(shortcutIntent(Libre3LauncherShortcuts.ACTION_LOGBOOK)).use {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodes(hasText("No notes yet")).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
