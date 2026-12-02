// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP12d1, rule 3). Read-only for the implementing worker.
// Runtime permissions: Bluetooth scan and connect (API 31+, the app's minSdk), notifications from API 33.
package io.github.muelli.freistil

import android.Manifest
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3PermissionsTest {

    @Test
    fun api31NeedsTheTwoBluetoothPermissions() {
        assertThat(Libre3Permissions.required(31))
            .containsExactly(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT).inOrder()
    }

    @Test
    fun api33AndLaterAlsoNeedNotifications() {
        assertThat(Libre3Permissions.required(33)).containsExactly(
            Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS,
        ).inOrder()
        assertThat(Libre3Permissions.required(35)).contains(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun noLocationPermissionIsEverAsked() {
        assertThat(Libre3Permissions.required(35).none { it.contains("LOCATION") }).isTrue()
    }

    @Test
    fun missingListsOnlyWhatIsNotGranted() {
        val app = RuntimeEnvironment.getApplication()
        assertThat(Libre3Permissions.missing(app)).containsExactlyElementsIn(Libre3Permissions.required(35))
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        assertThat(Libre3Permissions.missing(app)).containsExactly(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertThat(Libre3Permissions.missing(app)).isEmpty()
    }
}
