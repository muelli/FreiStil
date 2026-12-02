// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol

import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalPage
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading

/** Every record the sensor sends, for the store. The driver calls it on its BLE thread. */
interface Libre3DataWatcher {
    fun onRealtime(identity: Libre3SensorIdentity, reading: Libre3GlucoseReading) {}
    fun onClinical(identity: Libre3SensorIdentity, record: Libre3ClinicalRecord) {}
    fun onHistoricalPage(identity: Libre3SensorIdentity, page: Libre3HistoricalPage) {}
}
