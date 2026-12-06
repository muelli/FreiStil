// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP33, rule 3). Read-only for the implementing worker.
// D73: the demo has a sensor. Its widget shows the newest demo reading, not "No sensor connected".
package io.github.muelli.freistil.demo

import android.appwidget.AppWidgetManager
import android.widget.TextView
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.R
import io.github.muelli.freistil.widget.Libre3WidgetProvider
import io.github.muelli.freistil.widget.Libre3WidgetUpdater
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DemoWidgetTest {

    private val app = RuntimeEnvironment.getApplication()
    private val widgets = shadowOf(AppWidgetManager.getInstance(app))
    private var savedExecutor: Executor? = null

    // The provider asks for its own redraw when a widget is placed. That redraw is dropped here.
    @Before
    fun dropProviderRedraws() {
        savedExecutor = Libre3WidgetUpdater.executor
        Libre3WidgetUpdater.executor = Executor { }
    }

    @After
    fun restoreExecutor() {
        Libre3WidgetUpdater.executor = savedExecutor!!
    }

    @Test
    fun theDemoWidgetShowsTheNewestDemoReading() {
        val id = widgets.createWidgets(Libre3WidgetProvider::class.java, R.layout.widget_reading, 1)[0]
        // Room refuses the main thread, so the demo tick and the redraw run on another thread.
        val io = Executors.newSingleThreadExecutor()
        try {
            // An earlier test can fill the shared store first, so the count is not checked.
            io.submit<Int> { Libre3DemoRunner.forApp(app).tick(System.currentTimeMillis()) }.get()
            io.submit { Libre3WidgetUpdater.forApp(app).update() }.get()
        } finally {
            io.shutdown()
        }
        val view = widgets.getViewFor(id)
        val time = view.findViewById<TextView>(R.id.widget_time).text.toString()
        val value = view.findViewById<TextView>(R.id.widget_value).text.toString()
        assertThat(time).isNotEqualTo(app.getString(R.string.no_sensor))
        assertThat(time).isNotEqualTo(app.getString(R.string.reading_none))
        assertThat(value).isNotEqualTo(app.getString(R.string.widget_no_value))
    }
}
