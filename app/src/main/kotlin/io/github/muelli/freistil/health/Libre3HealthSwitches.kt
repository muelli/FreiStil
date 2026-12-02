// SPDX-License-Identifier: AGPL-3.0-or-later
// The two Health Connect switches of the settings (D69). A switch turns on only with its permission.
package io.github.muelli.freistil.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord

class Libre3HealthSwitches(
    private val settings: Libre3HealthSettings,
    private val granted: () -> Set<String>,
    private val request: (Set<String>) -> Unit,
    private val startSync: () -> Unit,
) {
    // The permission of the open request. Null when no request is open.
    private var pending: String? = null

    fun onWrite(on: Boolean) {
        if (!on) {
            settings.enabled = false
            return
        }
        if (grantedNow().contains(WRITE)) {
            turnWritingOn()
        } else {
            pending = WRITE
            request(setOf(WRITE))
        }
    }

    fun onShowOthers(on: Boolean) {
        if (!on) {
            settings.showOthers = false
            return
        }
        if (grantedNow().contains(READ)) {
            settings.showOthers = true
        } else {
            pending = READ
            request(setOf(READ))
        }
    }

    // Serves only the open request. The result can hold other grants too.
    fun onPermissionResult(result: Set<String>) {
        val asked = pending ?: return
        pending = null
        if (asked == WRITE && result.contains(WRITE)) turnWritingOn()
        if (asked == READ && result.contains(READ)) settings.showOthers = true
    }

    // Marks a full sync and starts it. The mirror then writes every reading.
    private fun turnWritingOn() {
        settings.enabled = true
        settings.needsFullSync = true
        startSync()
    }

    // Health Connect may be missing. Then nothing is granted.
    private fun grantedNow(): Set<String> = try {
        granted()
    } catch (e: Exception) {
        emptySet()
    }

    companion object {
        val WRITE: String = HealthPermission.getWritePermission(BloodGlucoseRecord::class)
        val READ: String = HealthPermission.getReadPermission(BloodGlucoseRecord::class)
    }
}
