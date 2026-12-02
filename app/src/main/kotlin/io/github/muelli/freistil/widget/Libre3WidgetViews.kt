// SPDX-License-Identifier: AGPL-3.0-or-later
// Builds the RemoteViews of the widget. Only RemoteViews-safe calls are used here.
package io.github.muelli.freistil.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import io.github.muelli.freistil.MainActivity
import io.github.muelli.freistil.R
import io.github.muelli.freistil.ui.Libre3TrendGlyph

object Libre3WidgetViews {

    fun build(context: Context, ui: Libre3WidgetUi): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_reading)
        views.setTextViewText(R.id.widget_value, ui.value ?: context.getString(R.string.widget_no_value))
        views.setTextViewText(R.id.widget_unit, ui.unit)
        setTrend(context, views, ui)
        val timeRes = if (ui.hasSensor) R.string.reading_none else R.string.no_sensor
        views.setTextViewText(R.id.widget_time, ui.timeText ?: context.getString(timeRes))
        // A tap on any part of the widget opens the app.
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        return views
    }

    private fun setTrend(context: Context, views: RemoteViews, ui: Libre3WidgetUi) {
        val glyph = ui.trend?.let { Libre3TrendGlyph.of(it) }
        if (glyph == null) {
            views.setViewVisibility(R.id.widget_trend, View.GONE)
            return
        }
        views.setTextViewText(R.id.widget_trend, glyph.first)
        views.setContentDescription(R.id.widget_trend, context.getString(glyph.second))
        views.setViewVisibility(R.id.widget_trend, View.VISIBLE)
    }
}
