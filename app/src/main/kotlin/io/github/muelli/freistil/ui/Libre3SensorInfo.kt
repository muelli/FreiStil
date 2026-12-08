// SPDX-License-Identifier: AGPL-3.0-or-later
// WP42, D105: the sensor details. Built from the stored sensor record.
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity

data class Libre3SensorInfo(
    val serial: String,
    val plus: Boolean,
    val activatedAtMs: Long?,
    val endsAtMs: Long?,
    val warmupMinutes: Int,
    val wearMinutes: Int,
) {

    companion object {
        fun from(identity: Libre3SensorIdentity): Libre3SensorInfo = Libre3SensorInfo(
            serial = identity.serialNumber,
            plus = identity.isPlus,
            // Zero marks an unknown activation time in the store.
            activatedAtMs = identity.activatedAtMs.takeIf { it > 0L },
            endsAtMs = Libre3SensorLife.endsAtMs(identity.activatedAtMs, identity.wearDurationMinutes),
            warmupMinutes = identity.warmupMinutes,
            wearMinutes = identity.wearDurationMinutes,
        )
    }
}
