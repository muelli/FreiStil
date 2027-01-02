// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP17, rule 3). Read-only for the implementing worker.
// D24, D26: keyboard shortcuts Ctrl+E export CSV, Ctrl+L export log, Ctrl+comma settings, Ctrl+N scan,
// F5 refresh. The system lists them (Meta+/) through onProvideKeyboardShortcuts.
package io.github.muelli.freistil

import android.content.Intent
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-mdpi")
class MainActivityShortcutsTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MainActivityTest.NoSensorGraph()).around(compose)

    private fun press(keyCode: Int, meta: Int = 0): Boolean {
        var handled = false
        compose.runOnUiThread {
            val down = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, keyCode, 0, meta)
            val up = KeyEvent(0L, 0L, KeyEvent.ACTION_UP, keyCode, 0, meta)
            handled = compose.activity.dispatchKeyEvent(down)
            compose.activity.dispatchKeyEvent(up)
        }
        compose.waitForIdle()
        return handled
    }

    private fun ctrl(keyCode: Int) = press(keyCode, KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON)

    @Test
    fun theSystemListsTheSevenShortcuts() {
        val groups = mutableListOf<KeyboardShortcutGroup>()
        compose.activity.onProvideKeyboardShortcuts(groups, null, 0)
        val items = groups.flatMap { it.items }
        assertThat(items.map { it.label.toString() to (it.keycode to it.modifiers) }).containsExactly(
            "Export readings (CSV)" to (KeyEvent.KEYCODE_E to KeyEvent.META_CTRL_ON),
            "Export log" to (KeyEvent.KEYCODE_L to KeyEvent.META_CTRL_ON),
            "Settings" to (KeyEvent.KEYCODE_COMMA to KeyEvent.META_CTRL_ON),
            "Scan sensor" to (KeyEvent.KEYCODE_N to KeyEvent.META_CTRL_ON),
            "Refresh" to (KeyEvent.KEYCODE_F5 to 0),
            "Back" to (KeyEvent.KEYCODE_ESCAPE to 0),
            "Keyboard shortcuts" to (KeyEvent.KEYCODE_SLASH to KeyEvent.META_CTRL_ON),
        )
        assertThat(groups.single().label.toString()).isEqualTo("FreiStil")
    }

    @Test
    fun ctrlCommaOpensTheSettings() {
        assertThat(ctrl(KeyEvent.KEYCODE_COMMA)).isTrue()
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
    }

    @Test
    fun ctrlNOpensTheScanScreen() {
        assertThat(ctrl(KeyEvent.KEYCODE_N)).isTrue()
        compose.onNodeWithText("A new sensor starts its wear time at the first scan.").assertIsDisplayed()
    }

    @Test
    fun ctrlCommaFromTheScanScreenLeavesItForTheSettings() {
        ctrl(KeyEvent.KEYCODE_N)
        ctrl(KeyEvent.KEYCODE_COMMA)
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
        compose.onNodeWithText("A new sensor starts its wear time at the first scan.").assertDoesNotExist()
    }

    @Test
    fun ctrlEOpensTheSavePickerForTheCsv() {
        assertThat(ctrl(KeyEvent.KEYCODE_E)).isTrue()
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertThat(request.action).isEqualTo(Intent.ACTION_CREATE_DOCUMENT)
        assertThat(request.type).isEqualTo("text/csv")
    }

    @Test
    fun ctrlLOpensTheSavePickerForTheLog() {
        assertThat(ctrl(KeyEvent.KEYCODE_L)).isTrue()
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertThat(request.action).isEqualTo(Intent.ACTION_CREATE_DOCUMENT)
        assertThat(request.type).isEqualTo("text/plain")
    }

    @Test
    fun f5IsHandledOnTheHomeScreen() {
        assertThat(press(KeyEvent.KEYCODE_F5)).isTrue()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun lettersWithoutCtrlAreNotShortcuts() {
        assertThat(press(KeyEvent.KEYCODE_E)).isFalse()
        assertThat(press(KeyEvent.KEYCODE_N)).isFalse()
        // The permission request also starts an activity. Only a save picker counts here.
        val started = generateSequence { shadowOf(compose.activity).nextStartedActivityForResult }.toList()
        assertThat(started.map { it.intent.action }).doesNotContain(Intent.ACTION_CREATE_DOCUMENT)
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    // WP49d1, D117: Esc acts as back.
    fun escapeGoesBackFromTheSettings() {
        ctrl(KeyEvent.KEYCODE_COMMA)
        assertThat(press(KeyEvent.KEYCODE_ESCAPE)).isTrue()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
        compose.onNodeWithText("Glucose unit").assertDoesNotExist()
    }

    @Test
    fun escapeGoesBackFromTheScanScreen() {
        ctrl(KeyEvent.KEYCODE_N)
        assertThat(press(KeyEvent.KEYCODE_ESCAPE)).isTrue()
        compose.onNodeWithText("A new sensor starts its wear time at the first scan.").assertDoesNotExist()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun escapeOnTheHomeScreenDoesNotCloseTheApp() {
        assertThat(press(KeyEvent.KEYCODE_ESCAPE)).isFalse()
        assertThat(compose.activity.isFinishing).isFalse()
        compose.onNodeWithText("No sensor connected").assertIsDisplayed()
    }

    @Test
    fun escapeWithCtrlIsNotBack() {
        ctrl(KeyEvent.KEYCODE_COMMA)
        assertThat(ctrl(KeyEvent.KEYCODE_ESCAPE)).isFalse()
        compose.onNodeWithText("Glucose unit").assertIsDisplayed()
    }

    @Test
    // Ctrl+/ shows the list.
    fun ctrlSlashIsHandled() {
        assertThat(ctrl(KeyEvent.KEYCODE_SLASH)).isTrue()
        assertThat(press(KeyEvent.KEYCODE_SLASH)).isFalse()
    }
}
