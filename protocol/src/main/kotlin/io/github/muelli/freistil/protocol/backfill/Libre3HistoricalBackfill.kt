// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from LibreCRKit@a86b92f:Sources/LibreCRKit/DataPlane/HistoricalBackfill.swift (MIT, see NOTICE).
package io.github.muelli.freistil.protocol.backfill

/** A missing range between two samples. Both life counts are sample life counts. */
data class Libre3BackfillGap(val afterLifeCount: Int, val beforeLifeCount: Int)

/** Collects historical pages and reports their order and gaps (HistoricalBackfill.swift lines 13-53). */
class Libre3HistoricalBackfill {

    private val pages = mutableListOf<Libre3HistoricalPage>()

    /** Adds one page. Pages can arrive in any order. */
    fun append(page: Libre3HistoricalPage) {
        pages += page
    }

    /** All samples from all pages, sorted by life count. */
    val samples: List<Libre3HistoricalSample>
        get() = pages.flatMap { it.samples }.sortedBy { it.lifeCount }

    /** The lowest life count, or null when empty. */
    val firstLifeCount: Int? get() = samples.firstOrNull()?.lifeCount

    /** The highest life count, or null when empty. */
    val lastLifeCount: Int? get() = samples.lastOrNull()?.lifeCount

    /** Each place where the next sample is more than one interval after the previous one. */
    val gaps: List<Libre3BackfillGap>
        get() {
            val ordered = samples
            if (ordered.size <= 1) return emptyList()
            return ordered.zipWithNext().mapNotNull { (previous, next) ->
                // A gap exists when the next sample is more than one interval after the previous one.
                if (next.lifeCount > previous.lifeCount + Libre3HistoricalPage.SAMPLE_SPACING_LIFE_COUNTS) {
                    Libre3BackfillGap(previous.lifeCount, next.lifeCount)
                } else {
                    null
                }
            }
        }

    /** True when no gaps exist. */
    val isContiguous: Boolean get() = gaps.isEmpty()
}
