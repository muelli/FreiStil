// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP44, rule 3). Read-only for the implementing worker.
// D107: translation infrastructure only, no translations (human). Debug builds have the pseudo-locales
// en-XA (accented, longer) and ar-XB (right to left). Every visible text comes from resources.
package io.github.muelli.freistil

import android.view.View
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.github.muelli.freistil.alarm.Libre3AlarmConfig
import io.github.muelli.freistil.health.Libre3HealthAvailability
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialState
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.settings.Libre3HealthUi
import io.github.muelli.freistil.settings.Libre3TargetRange
import io.github.muelli.freistil.settings.SettingsScreen
import io.github.muelli.freistil.stats.Libre3StatsRange
import io.github.muelli.freistil.stats.StatsSamples
import io.github.muelli.freistil.stats.StatsScreen
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import io.github.muelli.freistil.ui.Libre3SensorInfo
import java.io.File
import java.util.Locale
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rXA-w411dp-h891dp-xxhdpi")
class TranslationReadyTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun fixedZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun debugBuildsHaveTheAccentedPseudoLocale() {
        val english = "Settings"
        val pseudo = context.getString(R.string.home_settings)
        assertThat(pseudo).isNotEqualTo(english)
        assertThat(pseudo).startsWith("[")
    }

    @Test
    @Config(qualifiers = "ar-rXB")
    fun debugBuildsHaveTheRightToLeftPseudoLocale() {
        assertThat(context.resources.configuration.layoutDirection).isEqualTo(View.LAYOUT_DIRECTION_RTL)
        assertThat(context.getString(R.string.home_settings)).isNotEqualTo("Settings")
    }

    @Test
    fun theBuildMakesALocaleConfig() {
        // generateLocaleConfig adds this resource and links it from the manifest.
        val id = context.resources.getIdentifier("_generated_res_locale_config", "xml", context.packageName)
        assertThat(id).isNotEqualTo(0)
    }

    @Test
    fun theDefaultLanguageIsDeclared() {
        // Unit tests run in the module directory.
        val properties = File("src/main/res/resources.properties").readLines()
        assertThat(properties).contains("unqualifiedResLocale=en-US")
    }

    @Test
    fun theTranslatorGuideExists() {
        val guide = File("../docs/TRANSLATING.md")
        assertThat(guide.exists()).isTrue()
        assertThat(guide.readText()).contains("values-")
    }

    // English left after the pseudo-locale wraps every resource string in [ ].
    private fun leftoverEnglish(): List<String> {
        val texts = compose.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { node ->
                val config = node.config
                val text = config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }
                val description = config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
                val edit = listOfNotNull(config.getOrElseNullable(SemanticsProperties.EditableText) { null }?.text)
                text + description + edit
            }
        return texts.filter { it !in KEPT && it.replace(BRACKETED, "").replace(UNITS, "").contains(WORD) }
    }

    private fun assertNoEnglish(screen: String) {
        assertWithMessage("English text on $screen").that(leftoverEnglish()).isEmpty()
    }

    @Test
    fun theHomeScreenHasNoFixedEnglish() {
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.fresh) } }
        assertNoEnglish("home")
    }

    @Test
    fun theHomeScreenWithoutASensorHasNoFixedEnglish() {
        compose.setContent { FreiStilTheme { HomeScreen(HomeSamples.noSensor) } }
        assertNoEnglish("home without sensor")
    }

    @Test
    fun theStatisticsHaveNoFixedEnglish() {
        compose.setContent {
            FreiStilTheme {
                StatsScreen(Libre3StatsRange.DAYS_7, StatsSamples.week, Libre3GlucoseUnit.MGDL, onRange = {}, onBack = {})
            }
        }
        assertNoEnglish("statistics")
    }

    @Test
    fun theSensorDetailsHaveNoFixedEnglish() {
        // Unknown times: date formats come from java.time, not from resources.
        val info = Libre3SensorInfo("0AAAAAAAA", true, null, null, 60, 21_600)
        compose.setContent { FreiStilTheme { SensorInfoScreen(info, 0L, onBack = {}) } }
        assertNoEnglish("sensor details")
    }

    @Test
    fun theSettingsHaveNoFixedEnglish() {
        compose.setContent {
            FreiStilTheme {
                SettingsScreen(
                    unit = Libre3GlucoseUnit.MGDL,
                    logLevel = Libre3LogLevel.INFO,
                    onUnit = {},
                    onLogLevel = {},
                    onBack = {},
                    keyMaterial = Libre3KeyMaterialState.IMPORTED,
                    onImport = {},
                    onExportReadings = {},
                    onExportLog = {},
                    health = Libre3HealthUi(Libre3HealthAvailability.AVAILABLE, write = true, showOthers = false),
                    alarms = Libre3AlarmConfig(),
                    targetRange = Libre3TargetRange(),
                )
            }
        }
        assertNoEnglish("settings")
    }

    // WP49b: the arrow vector mirrors itself.
    private fun showBack(): androidx.compose.ui.unit.LayoutDirection {
        var direction: androidx.compose.ui.unit.LayoutDirection? = null
        compose.setContent {
            direction = androidx.compose.ui.platform.LocalLayoutDirection.current
            FreiStilTheme { SensorInfoScreen(null, 0L, onBack = {}) }
        }
        val back = RuntimeEnvironment.getApplication().getString(R.string.back)
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(back)))
            .assertExists()
        val arrow = RuntimeEnvironment.getApplication().getDrawable(R.drawable.ic_symbol_arrow_back)!!
        assertThat(arrow.isAutoMirrored).isTrue()
        return direction!!
    }

    @Test
    @Config(qualifiers = "ar-rXB")
    fun theBackArrowPointsTheOtherWayInRightToLeft() {
        assertThat(showBack()).isEqualTo(androidx.compose.ui.unit.LayoutDirection.Rtl)
    }

    @Test
    fun theBackArrowPointsLeftInLeftToRight() {
        assertThat(showBack()).isEqualTo(androidx.compose.ui.unit.LayoutDirection.Ltr)
    }

    private companion object {
        val BRACKETED = Regex("\\[[^\\]]*\\]")
        // D107: unit symbols stay as they are, as in the alarm texts.
        val UNITS = Regex("mg/dL|mmol/L|mmol/mol")
        // D107: the app name, the dummy serial and the log level names stay as they are.
        val KEPT = setOf("FreiStil", "0AAAAAAAA", "TRACE", "DEBUG", "INFO", "WARN", "ERROR")
        // Two ASCII letters in a row. Numbers, units in brackets and symbols pass.
        val WORD = Regex("[A-Za-z]{2,}")
    }
}
