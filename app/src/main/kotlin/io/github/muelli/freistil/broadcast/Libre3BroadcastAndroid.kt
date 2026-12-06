// SPDX-License-Identifier: AGPL-3.0-or-later
// Android parts of the xDrip broadcast (D71): the intent, the saved choice and the receiver list.
// Keys: xDrip@bc85cfc:app/src/main/java/com/eveningoutpost/dexdrip/utilitymodels/Intents.java:9-16, 23.
package io.github.muelli.freistil.broadcast

import android.content.Context
import android.content.Intent

private const val ACTION = "com.eveningoutpost.dexdrip.BgEstimate"
private const val EXTRA_BG_ESTIMATE = "com.eveningoutpost.dexdrip.Extras.BgEstimate"
private const val EXTRA_TIME = "com.eveningoutpost.dexdrip.Extras.Time"
private const val EXTRA_BG_SLOPE = "com.eveningoutpost.dexdrip.Extras.BgSlope"
private const val EXTRA_BG_SLOPE_NAME = "com.eveningoutpost.dexdrip.Extras.BgSlopeName"
private const val EXTRA_SENSOR_STARTED_AT = "com.eveningoutpost.dexdrip.Extras.SensorStartedAt"
private const val EXTRA_SOURCE_INFO = "com.eveningoutpost.dexdrip.Extras.SourceInfo"

/** Sends the payload to one package. No permission is needed on the sending side. */
class Libre3BroadcastSenderAndroid(private val context: Context) : Libre3BroadcastSender {

    override fun send(packageName: String, payload: Libre3XdripPayload) {
        val intent = Intent(ACTION)
            .putExtra(EXTRA_BG_ESTIMATE, payload.bgEstimateMgdl)
            .putExtra(EXTRA_TIME, payload.timeMs)
            .putExtra(EXTRA_BG_SLOPE, payload.slopeMgdlPerMs)
            .putExtra(EXTRA_BG_SLOPE_NAME, payload.slopeName)
            .putExtra(EXTRA_SENSOR_STARTED_AT, payload.sensorStartedAtMs)
            .putExtra(EXTRA_SOURCE_INFO, payload.sourceInfo)
            .setPackage(packageName)
            // Stopped apps receive it too. The receiver app may not run yet.
            .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
        context.sendBroadcast(intent)
    }
}

/** The choice as the user saved it. Plain shared preferences. Off by default. */
class Libre3BroadcastSettings(context: Context) : Libre3BroadcastConfig {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /** Default: false. */
    override var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).commit()
        }

    /** Default: none. */
    override var packages: Set<String>
        get() = prefs.getStringSet(KEY_PACKAGES, null)?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_PACKAGES, value.toSet()).commit()
        }

    /** Default: 0. */
    override var lastSentMs: Long
        get() = prefs.getLong(KEY_LAST_SENT_MS, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LAST_SENT_MS, value).commit()
        }

    private companion object {
        const val FILE_NAME = "freistil_broadcast"
        const val KEY_ENABLED = "enabled"
        const val KEY_PACKAGES = "packages"
        const val KEY_LAST_SENT_MS = "last_sent_ms"
    }
}

data class Libre3BroadcastApp(val packageName: String, val label: String)

/** What the settings screen shows. [apps] are the receivers on this phone. */
data class Libre3BroadcastChoice(
    val enabled: Boolean,
    val apps: List<Libre3BroadcastApp>,
    val chosen: Set<String>,
)

object Libre3BroadcastReceivers {

    /** Apps on this phone that declare a receiver for the action. This app is left out. */
    fun installed(context: Context): List<Libre3BroadcastApp> {
        val pm = context.packageManager
        return pm.queryBroadcastReceivers(Intent(ACTION), 0)
            .mapNotNull { info ->
                info.activityInfo?.let { ai ->
                    Libre3BroadcastApp(ai.packageName, ai.applicationInfo?.loadLabel(pm)?.toString() ?: ai.packageName)
                }
            }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedWith(compareBy({ it.label }, { it.packageName }))
    }
}
