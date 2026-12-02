// SPDX-License-Identifier: AGPL-3.0-or-later
// Asks for a widget redraw for each live reading. Older data does not change the value.
package io.github.muelli.freistil.widget

import io.github.muelli.freistil.protocol.Libre3DataWatcher
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading

class Libre3WidgetWatcher(private val requestUpdate: () -> Unit) : Libre3DataWatcher {

    override fun onRealtime(identity: Libre3SensorIdentity, reading: Libre3GlucoseReading) {
        requestUpdate()
    }
}
