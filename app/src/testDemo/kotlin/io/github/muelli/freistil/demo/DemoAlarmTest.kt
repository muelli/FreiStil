// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29c2, rule 3). Read-only for the implementing worker.
// D79: the demo app has no alarms, so it has no alarm receiver and plans no wake-ups.
package io.github.muelli.freistil.demo

import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DemoAlarmTest {

    private val app get() = RuntimeEnvironment.getApplication()

    @Test
    fun noAlarmReceiverAndNoWakeUpPermission() {
        val info = app.packageManager.getPackageInfo(
            app.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_RECEIVERS,
        )
        assertThat(info.receivers.orEmpty().map { it.name })
            .doesNotContain("io.github.muelli.freistil.alarm.Libre3AlarmReceiver")
        assertThat(info.requestedPermissions?.toList().orEmpty())
            .containsNoneOf("android.permission.USE_EXACT_ALARM", "android.permission.SCHEDULE_EXACT_ALARM")
    }
}
