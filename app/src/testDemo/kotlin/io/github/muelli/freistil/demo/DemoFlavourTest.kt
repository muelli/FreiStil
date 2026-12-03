// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP25c, rule 3). Read-only for the implementing worker.
// D73: the demo app has its own ID, asks for no sensor or Health Connect permission and has no sensor service.
package io.github.muelli.freistil.demo

import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.BuildConfig
import io.github.muelli.freistil.Libre3Permissions
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DemoFlavourTest {

    private val app get() = RuntimeEnvironment.getApplication()

    private val info get() = app.packageManager.getPackageInfo(
        app.packageName,
        PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_ACTIVITIES,
    )

    @Test
    fun theDemoHasItsOwnId() {
        assertThat(app.packageName).isEqualTo("io.github.muelli.freistil.demo")
        assertThat(BuildConfig.DEMO).isTrue()
    }

    @Test
    fun noSensorOrHealthPermission() {
        val requested = info.requestedPermissions?.toList().orEmpty()
        assertThat(requested).containsNoneOf(
            "android.permission.NFC",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.health.READ_BLOOD_GLUCOSE",
            "android.permission.health.WRITE_BLOOD_GLUCOSE",
        )
        assertThat(Libre3Permissions.required()).isEmpty()
    }

    @Test
    fun noSensorOrHealthServiceOrHealthScreen() {
        // Room may add its own service. The sensor and Health Connect services must not be there.
        assertThat(info.services.orEmpty().map { it.name }).containsNoneOf(
            "io.github.muelli.freistil.service.Libre3SensorService",
            "androidx.health.platform.client.impl.sdkservice.HealthDataSdkService",
        )
        // Debug builds also hold the empty Compose test activity. The Health Connect screens must not be there.
        val activities = info.activities.orEmpty().map { it.name }
        assertThat(activities).contains("io.github.muelli.freistil.MainActivity")
        assertThat(activities).containsNoneOf(
            "io.github.muelli.freistil.health.Libre3HealthPrivacyActivity",
            "io.github.muelli.freistil.health.Libre3HealthPermissionUsage",
        )
    }
}
