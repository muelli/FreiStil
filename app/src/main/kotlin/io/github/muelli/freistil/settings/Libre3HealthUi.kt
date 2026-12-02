// SPDX-License-Identifier: AGPL-3.0-or-later
// Lead contract for WP19c (D69): the Health Connect part of the settings screen.
package io.github.muelli.freistil.settings

import io.github.muelli.freistil.health.Libre3HealthAvailability

data class Libre3HealthUi(
    val availability: Libre3HealthAvailability,
    /** Write this app's readings to Health Connect. */
    val write: Boolean,
    /** Show other apps' glucose in the graph. */
    val showOthers: Boolean,
)
