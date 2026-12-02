// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import android.app.Application
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialInstaller

class FreiStilApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Libre3KeyMaterialInstaller.install(this)
    }
}
