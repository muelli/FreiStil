// SPDX-License-Identifier: AGPL-3.0-or-later
// Lead contract for WP19c (D69): what the settings show about Health Connect.
package io.github.muelli.freistil.health

enum class Libre3HealthAvailability {
    AVAILABLE,

    /** On Android 12 and 13 a missing Health Connect app reports this too (connect-client 1.1.0). */
    INSTALL_OR_UPDATE,
    NOT_AVAILABLE,
}
