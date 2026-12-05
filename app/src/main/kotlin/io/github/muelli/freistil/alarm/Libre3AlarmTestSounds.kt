// SPDX-License-Identifier: AGPL-3.0-or-later
// Alarm sound test of D81 (human decision): the demo app plays the alarm sounds on request.
package io.github.muelli.freistil.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager

enum class Libre3AlarmTestSound { URGENT, NORMAL, STOP }

/** Plays the default notification tone. */
class Libre3NotificationRingtone(context: Context) : Libre3AlarmSound {

    private val app = context.applicationContext
    private var playing: Ringtone? = null

    override fun start() {
        stop()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
        // The notification stream follows silent mode, like the low, high and signal loss alarms (D79).
        val ringtone = RingtoneManager.getRingtone(app, uri) ?: return
        ringtone.audioAttributes = notificationAttributes()
        ringtone.play()
        playing = ringtone
    }

    override fun stop() {
        playing?.stop()
        playing = null
    }

    companion object {
        fun notificationAttributes(): AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}

/** Plays one alarm sound at a time. Only the demo app offers these buttons. */
class Libre3AlarmTestSounds(
    private val urgent: Libre3AlarmSound,
    private val normal: Libre3AlarmSound,
) {

    fun play(sound: Libre3AlarmTestSound) {
        when (sound) {
            // Each test stops the other sound first. Only one sound plays.
            Libre3AlarmTestSound.URGENT -> {
                normal.stop()
                urgent.start()
            }
            Libre3AlarmTestSound.NORMAL -> {
                urgent.stop()
                normal.start()
            }
            Libre3AlarmTestSound.STOP -> {
                urgent.stop()
                normal.stop()
            }
        }
    }

    companion object {
        fun forApp(context: Context) =
            Libre3AlarmTestSounds(Libre3AlarmRingtone(context), Libre3NotificationRingtone(context))
    }
}
