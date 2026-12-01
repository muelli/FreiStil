// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from LibreCRKit@a86b92f:Sources/LibreCRKit/DataPlane/HistoricalReadingPage.swift (MIT, see NOTICE).
package io.github.muelli.freistil.protocol.backfill

import io.github.muelli.freistil.protocol.parse.Libre3GlucoseParser
import io.github.muelli.freistil.protocol.parse.Libre3ParseException

/** One historical record: a life count and a raw sensor value. */
data class Libre3HistoricalSample(val lifeCount: Int, val rawValue: Int) {
    val glucoseMgdl: Int? get() = Libre3GlucoseParser.displayValue(rawValue)
}

/**
 * One historical page: a start life count and six raw values.
 *
 * The plaintext is seven little-endian 16-bit words. Word 0 is the start life count.
 * Words 1 to 6 are the raw values (HistoricalReadingPage.swift lines 17-45).
 */
class Libre3HistoricalPage(val startLifeCount: Int, val values: List<Int>) {

    /** The samples. Each one is [SAMPLE_SPACING_LIFE_COUNTS] after the previous one. */
    val samples: List<Libre3HistoricalSample>
        get() = values.mapIndexed { index, value ->
            Libre3HistoricalSample(
                lifeCount = startLifeCount + index * SAMPLE_SPACING_LIFE_COUNTS,
                rawValue = value,
            )
        }

    /** The life count of the last value. */
    val endLifeCount: Int
        get() = startLifeCount + (values.size - 1) * SAMPLE_SPACING_LIFE_COUNTS

    companion object {
        // Plaintext size in bytes (HistoricalReadingPage.swift line 17).
        const val PLAINTEXT_SIZE = 14

        // Life counts between two values (HistoricalReadingPage.swift line 18).
        const val SAMPLE_SPACING_LIFE_COUNTS = 5

        /** Reads one historical page. Refuses any plaintext that is not 14 bytes. */
        fun parse(plaintext: ByteArray): Libre3HistoricalPage {
            // Size check (HistoricalReadingPage.swift lines 23-32).
            if (plaintext.size != PLAINTEXT_SIZE) {
                throw Libre3ParseException("a historical page is $PLAINTEXT_SIZE bytes, this one is ${plaintext.size}")
            }
            // Each word is two bytes, low byte first (HistoricalReadingPage.swift lines 23-32).
            val words = List(plaintext.size / 2) { index ->
                (plaintext[index * 2].toInt() and 0xFF) or ((plaintext[index * 2 + 1].toInt() and 0xFF) shl 8)
            }
            return Libre3HistoricalPage(startLifeCount = words[0], values = words.drop(1))
        }
    }
}
