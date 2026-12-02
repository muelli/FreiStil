// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import android.app.Application
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialInstaller
import io.github.muelli.freistil.log.Libre3AndroidLogSink
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.settings.Libre3Settings

class FreiStilApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Libre3Log.sink = Libre3AndroidLogSink(Libre3AndroidLogSink.folder(this))
        Libre3Log.minLevel = Libre3Settings(this).logLevel
        Libre3KeyMaterialInstaller.install(this)
    }
}
