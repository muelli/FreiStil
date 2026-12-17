// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.annotation.WorkerThread

// D121: app icon shortcuts.
object Libre3LauncherShortcuts {

    const val ACTION_SCAN = "io.github.muelli.freistil.action.SCAN"
    const val ACTION_STATISTICS = "io.github.muelli.freistil.action.STATISTICS"
    const val ACTION_LOGBOOK = "io.github.muelli.freistil.action.LOGBOOK"

    @WorkerThread
    // The demo has no scan (D73).
    fun publish(context: Context, demo: Boolean) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        val entries = buildList {
            if (!demo) add(Entry("scan", ACTION_SCAN, R.string.home_scan_sensor, R.drawable.ic_shortcut_scan))
            add(Entry("statistics", ACTION_STATISTICS, R.string.home_statistics, R.drawable.ic_shortcut_statistics))
            add(Entry("logbook", ACTION_LOGBOOK, R.string.home_logbook, R.drawable.ic_shortcut_logbook))
        }
        manager.setDynamicShortcuts(
            entries.mapIndexed { rank, entry -> entry.toShortcut(context, rank) },
        )
    }

    private class Entry(val id: String, val action: String, val label: Int, val icon: Int) {
        fun toShortcut(context: Context, rank: Int): ShortcutInfo {
            // Reuses a running copy.
            val intent = Intent(action)
                .setClassName(context, MainActivity::class.java.name)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            return ShortcutInfo.Builder(context, id)
                .setShortLabel(context.getString(label))
                .setIcon(Icon.createWithResource(context, icon))
                .setIntent(intent)
                .setRank(rank)
                .build()
        }
    }
}
