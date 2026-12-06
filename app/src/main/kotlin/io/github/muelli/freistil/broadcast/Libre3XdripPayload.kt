// SPDX-License-Identifier: AGPL-3.0-or-later
// The xDrip broadcast payload (D71, D86).
// Keys: xDrip@bc85cfc:app/src/main/java/com/eveningoutpost/dexdrip/utilitymodels/Intents.java:9-16, 23.
// Slope: Juggluco@81f5968:Common/src/main/java/tk/glucodata/SendLikexDrip.java:75-86, 89-104.
package io.github.muelli.freistil.broadcast

import io.github.muelli.freistil.store.readings.Libre3StoredReading

/**
 * One live reading as the xDrip extras carry it.
 *
 * @param slopeMgdlPerMs rate per minute divided by 60000. NaN when the sensor gave no rate.
 */
data class Libre3XdripPayload(
    val bgEstimateMgdl: Double,
    val timeMs: Long,
    val slopeMgdlPerMs: Double,
    val slopeName: String,
    val sensorStartedAtMs: Long,
    val sourceInfo: String,
) {

    companion object {
        private const val MS_PER_MINUTE = 60000.0
        const val SOURCE_INFO = "Libre3"

        /** Null for a row that is not usable or has no value. Such a row is never sent. */
        fun from(row: Libre3StoredReading, sensorStartedAtMs: Long): Libre3XdripPayload? {
            val glucose = row.glucoseMgdl
            if (!row.usable || glucose == null) return null
            val rate = row.rateOfChangeMgdlPerMin
            return Libre3XdripPayload(
                bgEstimateMgdl = glucose.toDouble(),
                timeMs = row.timestampMs,
                slopeMgdlPerMs = rate?.let { it / MS_PER_MINUTE } ?: Double.NaN,
                slopeName = Libre3XdripTrend.slopeName(rate),
                sensorStartedAtMs = sensorStartedAtMs,
                sourceInfo = SOURCE_INFO,
            )
        }
    }
}

/** The xDrip trend names. Ported from xDrip@bc85cfc Dex_Constants.java:87-96, 144-156. */
object Libre3XdripTrend {

    // Each threshold is in mg/dL per minute. The list runs from the highest rate down.
    private val table = listOf(
        40.0 to "DoubleUp",
        3.5 to "SingleUp",
        2.0 to "FortyFiveUp",
        1.0 to "Flat",
        -1.0 to "FortyFiveDown",
        -2.0 to "SingleDown",
        -3.5 to "DoubleDown",
    )

    /** "NONE" for a missing or NaN rate. Otherwise the name of the lowest threshold that the rate does not exceed. */
    fun slopeName(ratePerMinute: Double?): String {
        if (ratePerMinute == null || ratePerMinute.isNaN()) return "NONE"
        var name = "NONE"
        for ((threshold, trendName) in table) {
            // xDrip returns the trend before the first threshold the rate exceeds.
            if (ratePerMinute > threshold) return name
            name = trendName
        }
        return name
    }
}
