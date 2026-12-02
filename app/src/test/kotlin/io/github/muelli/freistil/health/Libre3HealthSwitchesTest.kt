// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP19c, rule 3). Read-only for the implementing worker.
// D69: a switch turns on only when its permission is granted, now or after the system request.
// Turning writing on marks a full sync due and starts it. Turning a switch off needs no permission.
package io.github.muelli.freistil.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3HealthSwitchesTest {

    private val write = HealthPermission.getWritePermission(BloodGlucoseRecord::class)
    private val read = HealthPermission.getReadPermission(BloodGlucoseRecord::class)

    private class FakeSettings(
        override var enabled: Boolean = false,
        override var needsFullSync: Boolean = false,
        override var showOthers: Boolean = false,
    ) : Libre3HealthSettings

    private val settings = FakeSettings()
    private var granted = emptySet<String>()
    private val requests = mutableListOf<Set<String>>()
    private var syncs = 0
    private val switches = Libre3HealthSwitches(settings, { granted }, { requests += it }, { syncs++ })

    @Test
    fun thePermissionsAreTheGlucoseOnes() {
        assertThat(Libre3HealthSwitches.WRITE).isEqualTo(write)
        assertThat(Libre3HealthSwitches.READ).isEqualTo(read)
    }

    @Test
    fun writingWithTheGrantTurnsOnAndStartsAFullSync() {
        granted = setOf(write)
        switches.onWrite(true)
        assertThat(settings.enabled).isTrue()
        assertThat(settings.needsFullSync).isTrue()
        assertThat(syncs).isEqualTo(1)
        assertThat(requests).isEmpty()
    }

    @Test
    fun writingWithoutTheGrantAsksAndStaysOff() {
        switches.onWrite(true)
        assertThat(requests).containsExactly(setOf(write))
        assertThat(settings.enabled).isFalse()
        assertThat(syncs).isEqualTo(0)
    }

    @Test
    fun aGrantedRequestTurnsWritingOn() {
        switches.onWrite(true)
        switches.onPermissionResult(setOf(write))
        assertThat(settings.enabled).isTrue()
        assertThat(settings.needsFullSync).isTrue()
        assertThat(syncs).isEqualTo(1)
    }

    @Test
    fun aRefusedRequestLeavesWritingOff() {
        switches.onWrite(true)
        switches.onPermissionResult(emptySet())
        assertThat(settings.enabled).isFalse()
        assertThat(syncs).isEqualTo(0)
    }

    @Test
    fun turningWritingOffNeedsNoPermission() {
        settings.enabled = true
        switches.onWrite(false)
        assertThat(settings.enabled).isFalse()
        assertThat(requests).isEmpty()
    }

    @Test
    fun otherAppsWithTheGrantTurnOn() {
        granted = setOf(read)
        switches.onShowOthers(true)
        assertThat(settings.showOthers).isTrue()
        assertThat(requests).isEmpty()
    }

    @Test
    fun otherAppsWithoutTheGrantAskAndAGrantTurnsThemOn() {
        switches.onShowOthers(true)
        assertThat(requests).containsExactly(setOf(read))
        assertThat(settings.showOthers).isFalse()
        switches.onPermissionResult(setOf(read))
        assertThat(settings.showOthers).isTrue()
        assertThat(settings.enabled).isFalse()
    }

    @Test
    fun aResultOnlyServesTheSwitchThatAsked() {
        switches.onShowOthers(true)
        // The system may report more grants than were asked for.
        switches.onPermissionResult(setOf(read, write))
        assertThat(settings.showOthers).isTrue()
        assertThat(settings.enabled).isFalse()
        assertThat(syncs).isEqualTo(0)
    }

    @Test
    fun aSecondResultChangesNothing() {
        switches.onShowOthers(true)
        switches.onPermissionResult(emptySet())
        switches.onPermissionResult(setOf(read))
        assertThat(settings.showOthers).isFalse()
    }

    @Test
    fun turningOtherAppsOffNeedsNoPermission() {
        settings.showOthers = true
        switches.onShowOthers(false)
        assertThat(settings.showOthers).isFalse()
        assertThat(requests).isEmpty()
    }
}
