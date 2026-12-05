// SPDX-License-Identifier: AGPL-3.0-or-later
// Asks for a D79 alarm check for each live reading.
package io.github.muelli.freistil.alarm

import io.github.muelli.freistil.protocol.Libre3DataWatcher
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading

class Libre3AlarmWatcher(private val requestCheck: () -> Unit) : Libre3DataWatcher {

    override fun onRealtime(identity: Libre3SensorIdentity, reading: Libre3GlucoseReading) {
        requestCheck()
    }
}
