// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP23, rule 3). Read-only for the implementing worker.
// D71, D86: the intent carries exactly the six extras; delivery is per package; the choice is stored.
// Keys: xDrip@bc85cfc:app/src/main/java/com/eveningoutpost/dexdrip/utilitymodels/Intents.java:9-16, 23.
package io.github.muelli.freistil.broadcast

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3BroadcastAndroidTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private val payload = Libre3XdripPayload(
        bgEstimateMgdl = 123.0,
        timeMs = 1_800_000_000_000L,
        slopeMgdlPerMs = 1.2 / 60000.0,
        slopeName = "FortyFiveUp",
        sensorStartedAtMs = 1_799_000_000_000L,
        sourceInfo = "Libre3",
    )

    @Test
    fun theIntentHasTheXdripActionAndExactlySixExtras() {
        Libre3BroadcastSenderAndroid(context).send("org.example.a", payload)
        val intent = shadowOf(RuntimeEnvironment.getApplication()).broadcastIntents.single()
        assertThat(intent.action).isEqualTo("com.eveningoutpost.dexdrip.BgEstimate")
        assertThat(intent.`package`).isEqualTo("org.example.a")
        assertThat(intent.flags and Intent.FLAG_INCLUDE_STOPPED_PACKAGES).isNotEqualTo(0)
        val extras = intent.extras!!
        assertThat(extras.keySet()).containsExactly(
            "com.eveningoutpost.dexdrip.Extras.BgEstimate",
            "com.eveningoutpost.dexdrip.Extras.Time",
            "com.eveningoutpost.dexdrip.Extras.BgSlope",
            "com.eveningoutpost.dexdrip.Extras.BgSlopeName",
            "com.eveningoutpost.dexdrip.Extras.SensorStartedAt",
            "com.eveningoutpost.dexdrip.Extras.SourceInfo",
        )
        assertThat(extras.getDouble("com.eveningoutpost.dexdrip.Extras.BgEstimate")).isEqualTo(123.0)
        assertThat(extras.getLong("com.eveningoutpost.dexdrip.Extras.Time")).isEqualTo(1_800_000_000_000L)
        assertThat(extras.getDouble("com.eveningoutpost.dexdrip.Extras.BgSlope")).isWithin(1e-12).of(1.2 / 60000.0)
        assertThat(extras.getString("com.eveningoutpost.dexdrip.Extras.BgSlopeName")).isEqualTo("FortyFiveUp")
        assertThat(extras.getLong("com.eveningoutpost.dexdrip.Extras.SensorStartedAt")).isEqualTo(1_799_000_000_000L)
        assertThat(extras.getString("com.eveningoutpost.dexdrip.Extras.SourceInfo")).isEqualTo("Libre3")
    }

    @Test
    fun theSettingsAreOffByDefault() {
        val settings = Libre3BroadcastSettings(context)
        assertThat(settings.enabled).isFalse()
        assertThat(settings.packages).isEmpty()
        assertThat(settings.lastSentMs).isEqualTo(0L)
    }

    @Test
    fun theSettingsSurviveANewInstance() {
        Libre3BroadcastSettings(context).apply {
            enabled = true
            packages = setOf("org.example.a")
            lastSentMs = 42L
        }
        val again = Libre3BroadcastSettings(context)
        assertThat(again.enabled).isTrue()
        assertThat(again.packages).containsExactly("org.example.a")
        assertThat(again.lastSentMs).isEqualTo(42L)
    }

    private fun receiver(packageName: String) = ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
            this.packageName = packageName
            name = "$packageName.Receiver"
            applicationInfo = ApplicationInfo().apply { this.packageName = packageName }
        }
    }

    @Test
    fun theInstalledReceiversAreListedOnceWithoutThisApp() {
        val pm = shadowOf(context.packageManager)
        val action = Intent("com.eveningoutpost.dexdrip.BgEstimate")
        pm.addResolveInfoForIntent(action, receiver("org.example.b"))
        pm.addResolveInfoForIntent(action, receiver("org.example.a"))
        pm.addResolveInfoForIntent(action, receiver("org.example.a"))
        pm.addResolveInfoForIntent(action, receiver(context.packageName))
        val apps = Libre3BroadcastReceivers.installed(context)
        assertThat(apps.map { it.packageName }).containsExactly("org.example.a", "org.example.b").inOrder()
    }

    @Test
    fun theManifestMayQueryTheReceivers() {
        // Android 11 and later hide other apps without a queries element for the action.
        val manifest = java.io.File("src/main/AndroidManifest.xml").readText()
        assertThat(manifest).contains("com.eveningoutpost.dexdrip.BgEstimate")
    }
}
