// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP29c2, rule 3). Read-only for the implementing worker.
// The receiver turns a wake-up into a check and the notification button into a snooze.
package io.github.muelli.freistil.alarm

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3AlarmReceiverTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val calls = mutableListOf<String>()

    private fun fakeGraph() {
        Libre3AlarmGraph.executor = Executor { it.run() }
        Libre3AlarmGraph.actions = object : Libre3AlarmGraph.Actions {
            override fun check(context: Context, nowMs: Long) { calls += "check" }
            override fun snooze(context: Context, nowMs: Long) { calls += "snooze" }
        }
    }

    @After
    fun reset() = Libre3AlarmGraph.resetForTests()

    @Test
    fun aWakeUpRunsACheck() {
        fakeGraph()
        Libre3AlarmReceiver().onReceive(context, Intent(Libre3AlarmReceiver.ACTION_CHECK))
        assertThat(calls).containsExactly("check")
    }

    @Test
    fun theSnoozeButtonSnoozes() {
        fakeGraph()
        Libre3AlarmReceiver().onReceive(context, Intent(Libre3AlarmReceiver.ACTION_SNOOZE))
        assertThat(calls).containsExactly("snooze")
    }

    @Test
    fun anOtherActionDoesNothing() {
        fakeGraph()
        Libre3AlarmReceiver().onReceive(context, Intent("something.else"))
        assertThat(calls).isEmpty()
    }

    @Test
    fun requestCheckRunsOnTheGraphExecutor() {
        fakeGraph()
        Libre3AlarmGraph.requestCheck(context)
        assertThat(calls).containsExactly("check")
    }

    @Test
    fun theReceiverIsNotExported() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_RECEIVERS)
        val receiver = info.receivers!!.single { it.name == Libre3AlarmReceiver::class.java.name }
        assertThat(receiver.exported).isFalse()
    }

    @Test
    fun theAppMayPlanExactWakeUps() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        // SCHEDULE_EXACT_ALARM is for Android 12 only (maxSdkVersion 32), so SDK 35 does not list it.
        assertThat(info.requestedPermissions!!.toList()).contains("android.permission.USE_EXACT_ALARM")
    }
}
