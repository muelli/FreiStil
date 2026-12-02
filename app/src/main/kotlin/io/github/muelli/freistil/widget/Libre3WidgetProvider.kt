// SPDX-License-Identifier: AGPL-3.0-or-later
// The receiver of the home screen widget. The system and the timed redraw both come here.
package io.github.muelli.freistil.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

class Libre3WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Libre3WidgetUpdater.requestUpdate(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) Libre3WidgetUpdater.requestUpdate(context)
    }

    companion object {
        const val ACTION_REFRESH = "io.github.muelli.freistil.action.WIDGET_REFRESH"
    }
}
