// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/commonMain/kotlin/app/aaps/plugins/libre3/Libre3GlucoseWatcher.kt
// Mechanical port: app.aaps.plugins.libre3 renamed to io.github.muelli.freistil.protocol; em-dashes made hyphens; nothing else changed.
package io.github.muelli.freistil.protocol

import io.github.muelli.freistil.protocol.parse.Libre3PatchStatus

/**
 * Callback surface of [Libre3CgmDriver]. The plugin in `:plugins:source` implements it.
 *
 * ⚠️ ASYNC IMPACT: the real driver calls these methods from its own BLE executor thread.
 * Do not block in [onGlucose]; hand the sample to a coroutine scope instead.
 */
interface Libre3GlucoseWatcher {

    fun onWarmup(state: Libre3WarmupState)
    fun onGlucose(sample: Libre3GlucoseSample)
    fun onSession(up: Boolean, reason: String?)
    fun onError(message: String, fatal: Boolean)

    /**
     * Every health message of the sensor, also a good one, so a watcher can tell when a fault is
     * over. Does nothing by default.
     */
    fun onPatchStatus(status: Libre3PatchStatus) {}
}
