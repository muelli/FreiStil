// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19c, rule 3). Read-only for the implementing worker.
// D69: Health Connect opens this screen to explain the permissions. It shows a short text and
// opens the full privacy notice in the browser. The manifest declares the glucose permissions,
// the rationale action, and the Android 14 permission usage entry (as xDrip@bc85cfc:
// app/src/main/AndroidManifest.xml:129-150).
package io.github.muelli.freistil.health

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class Libre3HealthPrivacyActivityTest {

    @get:Rule
    val compose = createAndroidComposeRule<Libre3HealthPrivacyActivity>()

    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun theScreenSaysWhatFreiStilWritesAndReads() {
        compose.onNodeWithText("FreiStil and Health Connect").assertIsDisplayed()
        compose.onNodeWithText(
            "When you turn on writing, FreiStil writes each usable glucose reading to Health Connect: the time and the value.",
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("FreiStil sends nothing over the internet.", substring = true)
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theButtonOpensTheFullNoticeInTheBrowser() {
        compose.onNodeWithText("Full privacy notice").performScrollTo().performClick()
        val intent = shadowOf(compose.activity).nextStartedActivity
        assertThat(intent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(intent.data).isEqualTo(Uri.parse("https://github.com/muelli/FreiStil/blob/main/docs/PRIVACY.md"))
        assertThat(Libre3HealthPrivacyActivity.PRIVACY_URL)
            .isEqualTo("https://github.com/muelli/FreiStil/blob/main/docs/PRIVACY.md")
    }

    @Test
    fun healthConnectFindsTheRationaleScreen() {
        val intent = Intent("androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE").setPackage(app.packageName)
        assertThat(app.packageManager.queryIntentActivities(intent, 0)).isNotEmpty()
    }

    @Test
    fun androidFourteenFindsThePermissionUsageScreen() {
        val intent = Intent("android.intent.action.VIEW_PERMISSION_USAGE")
            .addCategory("android.intent.category.HEALTH_PERMISSIONS")
            .setPackage(app.packageName)
        assertThat(app.packageManager.queryIntentActivities(intent, 0)).isNotEmpty()
    }

    @Test
    fun theManifestAsksForBothGlucosePermissions() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        assertThat(info.requestedPermissions!!.toList()).containsAtLeast(
            "android.permission.health.READ_BLOOD_GLUCOSE",
            "android.permission.health.WRITE_BLOOD_GLUCOSE",
        )
    }
}
