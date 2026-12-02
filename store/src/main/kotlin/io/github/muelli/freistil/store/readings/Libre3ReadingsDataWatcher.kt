// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

import io.github.muelli.freistil.protocol.Libre3DataWatcher
import io.github.muelli.freistil.protocol.backfill.Libre3ClinicalRecord
import io.github.muelli.freistil.protocol.backfill.Libre3HistoricalPage
import io.github.muelli.freistil.protocol.identity.Libre3SensorIdentity
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseReading

/** Writes every record of the sensor to the readings repository. */
class Libre3ReadingsDataWatcher(private val repository: Libre3ReadingRepository) : Libre3DataWatcher {

    override fun onRealtime(identity: Libre3SensorIdentity, reading: Libre3GlucoseReading) {
        repository.addRealtime(
            identity.serialNumber,
            identity.activatedAtMs,
            identity.wearDurationMinutes.takeIf { it > 0 },
            identity.warmupMinutes,
            reading,
        )
    }

    override fun onClinical(identity: Libre3SensorIdentity, record: Libre3ClinicalRecord) {
        repository.addClinical(
            identity.serialNumber,
            identity.activatedAtMs,
            identity.wearDurationMinutes.takeIf { it > 0 },
            identity.warmupMinutes,
            record,
        )
    }

    override fun onHistoricalPage(identity: Libre3SensorIdentity, page: Libre3HistoricalPage) {
        page.samples.forEach { sample ->
            repository.addHistorical(
                identity.serialNumber,
                identity.activatedAtMs,
                identity.wearDurationMinutes.takeIf { it > 0 },
                identity.warmupMinutes,
                sample,
            )
        }
    }
}
