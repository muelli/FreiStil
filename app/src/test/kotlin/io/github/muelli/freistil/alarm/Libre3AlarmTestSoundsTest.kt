// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP30, rule 3). Read-only for the implementing worker.
// D81: the demo app plays the two alarm sounds on request, so a user can check them without a sensor.
package io.github.muelli.freistil.alarm

import android.media.AudioAttributes
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric gives a real AudioAttributes.Builder; the plain android.jar stub throws.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Libre3AlarmTestSoundsTest {

    private class FakeSound(val name: String, val log: MutableList<String>) : Libre3AlarmSound {
        override fun start() { log += "$name start" }
        override fun stop() { log += "$name stop" }
    }

    private val log = mutableListOf<String>()
    private val sounds = Libre3AlarmTestSounds(urgent = FakeSound("urgent", log), normal = FakeSound("normal", log))

    @Test
    fun theUrgentTestStopsTheOtherSoundFirst() {
        sounds.play(Libre3AlarmTestSound.URGENT)
        assertThat(log).containsExactly("normal stop", "urgent start").inOrder()
    }

    @Test
    fun theNormalTestStopsTheOtherSoundFirst() {
        sounds.play(Libre3AlarmTestSound.NORMAL)
        assertThat(log).containsExactly("urgent stop", "normal start").inOrder()
    }

    @Test
    fun stopStopsBoth() {
        sounds.play(Libre3AlarmTestSound.STOP)
        assertThat(log).containsExactly("urgent stop", "normal stop")
    }

    @Test
    fun theNormalSoundFollowsThePhoneMode() {
        // The notification stream obeys silent mode, like the low, high and signal loss alarms.
        assertThat(Libre3NotificationRingtone.notificationAttributes().usage)
            .isEqualTo(AudioAttributes.USAGE_NOTIFICATION)
    }
}
