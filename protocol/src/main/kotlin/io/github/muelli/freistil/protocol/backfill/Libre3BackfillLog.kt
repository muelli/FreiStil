// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP24c, D72). The worker fills in the bodies.
package io.github.muelli.freistil.protocol.backfill

/** Texts of the DEBUG log lines for the backfill. Life counts only; no key bytes, PINs or serials. */
object Libre3BackfillLog {
    /** "backfill plan: now 1000, newest stored none, cursor none, next cursor 990/10". */
    fun plan(nowLifeCount: Int, newestStored: Int?, cursor: Libre3BackfillCursor?, next: Libre3BackfillCursor): String = TODO()

    /** "historic page: life counts 900..925, 6 samples". */
    fun page(page: Libre3HistoricalPage): String = TODO()

    /** "clinical record: life count 1234". */
    fun clinical(record: Libre3ClinicalRecord): String = TODO()
}
