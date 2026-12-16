// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP49b, rule 3). Read-only for the implementing worker.
// D117: Material Symbols vectors replace the text glyphs. Icon buttons show a tooltip.
package io.github.muelli.freistil

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class IconsTest {

    @get:Rule
    val compose = createComposeRule()

    private val glyphs = listOf("✎", "ⓘ", "∑", "⚙", "←", "→", "‹", "›", "«", "»", "+")

    private fun showHome() {
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh) } }
    }

    private fun count(text: String): Int =
        compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun theHomeButtonsHaveNoGlyphs() {
        showHome()
        listOf("Logbook", "Sensor details", "Statistics", "Settings").forEach {
            compose.onNodeWithContentDescription(it).assertExists()
        }
        glyphs.forEach { assertThat(count(it)).isEqualTo(0) }
    }

    @Test
    fun aLongPressShowsTheTooltip() {
        showHome()
        assertThat(count("Settings")).isEqualTo(0)
        compose.onNodeWithContentDescription("Settings").performTouchInput { longClick() }
        compose.waitForIdle()
        assertThat(count("Settings")).isEqualTo(1)
    }

    @Test
    fun theMouseShowsTheTooltip() {
        showHome()
        compose.onNodeWithContentDescription("Statistics").performMouseInput { moveTo(center) }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        assertThat(count("Statistics")).isEqualTo(1)
    }

    // Paths start in app/.
    private val main = File("src/main")

    @Test
    fun noScreenDrawsAGlyphButton() {
        val pattern = Regex("""Text\(\s*"(${glyphs.joinToString("|") { Regex.escape(it) }})"""")
        val hits = File(main, "kotlin").walk().filter { it.extension == "kt" }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line ->
                if (pattern.containsMatchIn(line)) "${file.name}:${i + 1}" else null
            }
        }.toList()
        assertThat(hits).isEmpty()
    }

    private val required = listOf(
        "arrow_back", "edit_note", "info", "bar_chart", "settings", "add",
        "chevron_left", "chevron_right", "keyboard_double_arrow_left", "keyboard_double_arrow_right",
    )

    // RTL mirrors these.
    private val mirrored = listOf(
        "arrow_back", "chevron_left", "chevron_right", "keyboard_double_arrow_left", "keyboard_double_arrow_right",
    )

    @Test
    fun theVectorsAreMaterialSymbols() {
        val drawables = File(main, "res/drawable")
        required.forEach { name ->
            val file = File(drawables, "ic_symbol_$name.xml")
            assertThat(file.exists()).isTrue()
            val xml = file.readText()
            // Material Symbols use a 960 unit viewport.
            assertThat(xml).contains("android:viewportWidth=\"960\"")
            // No AppCompat: use ?android:attr/.
            assertThat(xml).doesNotContain("\"?attr/")
            if (name in mirrored) assertThat(xml).contains("android:autoMirrored=\"true\"")
        }
    }

    @Test
    fun theVectorsCarryTheirLicence() {
        val reuse = File("../REUSE.toml").readText()
        assertThat(reuse).contains("app/src/main/res/drawable/ic_symbol_*.xml")
        assertThat(reuse).contains("Apache-2.0")
        assertThat(File("../REFERENCES.md").readText()).contains("material-design-icons")
    }
}
