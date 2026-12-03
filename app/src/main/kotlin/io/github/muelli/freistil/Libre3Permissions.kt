// SPDX-License-Identifier: AGPL-3.0-or-later
// Runtime permissions: Bluetooth scan and connect, notifications from API 33. No location.
package io.github.muelli.freistil

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object Libre3Permissions {

    fun required(sdkInt: Int = Build.VERSION.SDK_INT): List<String> {
        // D73: the demo has no sensor and asks for no permission.
        if (BuildConfig.DEMO) return emptyList()
        return buildList {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun missing(context: Context): List<String> = required().filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }
}
