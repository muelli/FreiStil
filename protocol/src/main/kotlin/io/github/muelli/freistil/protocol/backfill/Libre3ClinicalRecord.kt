// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from LibreCRKit@a86b92f:Sources/LibreCRKit/DataPlane/ClinicalReadingRecord.swift (MIT, see NOTICE).
package io.github.muelli.freistil.protocol.backfill

import io.github.muelli.freistil.protocol.parse.Libre3GlucoseParser
import io.github.muelli.freistil.protocol.parse.Libre3ParseException

/**
 * One clinical record. The clinical stream gives one record per minute.
 * The sensor buffers records while disconnected and sends them again on resubscribe.
 * The historic value belongs to `historicLifeCountEstimate`, not to `lifeCount`.
 *
 * Layout: seven little-endian 16-bit words (ClinicalReadingRecord.swift lines 13-22).
 */
data class Libre3ClinicalRecord(
    val lifeCount: Int,
    val rawSensorWord1: Int,
    val rawSensorWord2: Int,
    val rawSensorWord3: Int,
    val reservedWord: Int,
    val currentGlucoseRaw: Int,
    val historicGlucoseRaw: Int,
) {
    val currentGlucoseMgdl: Int? get() = Libre3GlucoseParser.displayValue(currentGlucoseRaw)

    val historicGlucoseMgdl: Int? get() = Libre3GlucoseParser.displayValue(historicGlucoseRaw)

    /** The life count that the historic value belongs to. Null when the lag is negative. */
    val historicLifeCountEstimate: Int?
        get() {
            val lagged = lifeCount - HISTORIC_LATENCY_LIFE_COUNTS
            // A negative lag has no estimate (ClinicalReadingRecord.swift lines 122-126).
            if (lagged < 0) return null
            // Snap down to the 5 minute grid (ClinicalReadingRecord.swift lines 122-126).
            return lagged - (lagged % HISTORIC_INTERVAL_LIFE_COUNTS)
        }

    companion object {
        // Plaintext size in bytes (ClinicalReadingRecord.swift lines 13-22).
        const val PLAINTEXT_SIZE = 14

        // Historic latency in life counts (ClinicalReadingRecord.swift lines 122-126).
        private const val HISTORIC_LATENCY_LIFE_COUNTS = 17

        // Historic interval in life counts (ClinicalReadingRecord.swift lines 122-126).
        private const val HISTORIC_INTERVAL_LIFE_COUNTS = 5

        /** Reads one clinical record. Refuses any plaintext that is not 14 bytes. */
        fun parse(plaintext: ByteArray): Libre3ClinicalRecord {
            if (plaintext.size != PLAINTEXT_SIZE) {
                throw Libre3ParseException("a clinical record is $PLAINTEXT_SIZE bytes, this one is ${plaintext.size}")
            }
            // Each word is two bytes, low byte first (ClinicalReadingRecord.swift lines 13-22).
            fun word(index: Int): Int =
                (plaintext[index * 2].toInt() and 0xFF) or ((plaintext[index * 2 + 1].toInt() and 0xFF) shl 8)
            return Libre3ClinicalRecord(
                lifeCount = word(0),
                rawSensorWord1 = word(1),
                rawSensorWord2 = word(2),
                rawSensorWord3 = word(3),
                reservedWord = word(4),
                currentGlucoseRaw = word(5),
                historicGlucoseRaw = word(6),
            )
        }
    }
}
