// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP18, rule 3). Read-only for the implementing worker.
// The widget layout: value (or "---"), unit, arrow with a spoken name, time or a status text.
// A tap opens the app.
package io.github.muelli.freistil.widget

import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.parse.Libre3Trend
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3WidgetViewsTest {

    private val context = RuntimeEnvironment.getApplication()

    private fun render(ui: Libre3WidgetUi): View =
        Libre3WidgetViews.build(context, ui).apply(context, FrameLayout(context))

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    @Test
    fun aFreshReadingShowsEveryPart() {
        val view = render(Libre3WidgetUi(true, "123", "mg/dL", Libre3Trend.RISING, "11:58"))
        assertThat(view.text(R.id.widget_value)).isEqualTo("123")
        assertThat(view.text(R.id.widget_unit)).isEqualTo("mg/dL")
        assertThat(view.text(R.id.widget_trend)).isEqualTo("↗")
        assertThat(view.findViewById<View>(R.id.widget_trend).contentDescription).isEqualTo("Rising")
        assertThat(view.text(R.id.widget_time)).isEqualTo("11:58")
    }

    @Test
    fun theFiveArrowsMatchTheApp() {
        val glyphs = listOf(
            Libre3Trend.FALLING_QUICKLY to "↓",
            Libre3Trend.FALLING to "↘",
            Libre3Trend.STABLE to "→",
            Libre3Trend.RISING to "↗",
            Libre3Trend.RISING_QUICKLY to "↑",
        )
        glyphs.forEach { (trend, glyph) ->
            assertThat(render(Libre3WidgetUi(true, "100", "mg/dL", trend, "11:58")).text(R.id.widget_trend))
                .isEqualTo(glyph)
        }
    }

    @Test
    fun aHiddenValueShowsDashesAndNoArrow() {
        val view = render(Libre3WidgetUi(true, null, "mg/dL", null, "11:54"))
        assertThat(view.text(R.id.widget_value)).isEqualTo("---")
        assertThat(view.findViewById<View>(R.id.widget_trend).visibility).isEqualTo(View.GONE)
        assertThat(view.text(R.id.widget_time)).isEqualTo("11:54")
    }

    @Test
    fun noReadingYetSaysSo() {
        val view = render(Libre3WidgetUi(true, null, "mg/dL", null, null))
        assertThat(view.text(R.id.widget_time)).isEqualTo("No reading yet")
    }

    @Test
    fun noSensorSaysSo() {
        val view = render(Libre3WidgetUi(false, null, "mg/dL", null, null))
        assertThat(view.text(R.id.widget_value)).isEqualTo("---")
        assertThat(view.text(R.id.widget_time)).isEqualTo("No sensor connected")
    }

    @Test
    fun aTapOpensTheApp() {
        val view = render(Libre3WidgetUi(true, "123", "mg/dL", Libre3Trend.STABLE, "11:58"))
        view.findViewById<View>(R.id.widget_root).performClick()
        val started = shadowOf(context).nextStartedActivity
        assertThat(started.component?.className).isEqualTo(MainActivity::class.java.name)
    }
}
