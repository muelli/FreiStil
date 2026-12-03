// SPDX-License-Identifier: AGPL-3.0-or-later
// DEBUG texts for the backfill (D72).
package io.github.muelli.freistil.protocol.backfill

/** Texts of the DEBUG log lines for the backfill. Life counts only; no key bytes, PINs or serials. */
object Libre3BackfillLog {
    /** "backfill plan: now 1000, newest stored none, cursor none, next cursor 990/10". */
    fun plan(nowLifeCount: Int, newestStored: Int?, cursor: Libre3BackfillCursor?, next: Libre3BackfillCursor): String =
        "backfill plan: now $nowLifeCount, newest stored ${newestStored ?: "none"}, " +
            "cursor ${cursor?.let(::text) ?: "none"}, next cursor ${text(next)}"

    /** "historic page: life counts 900..925, 6 samples". */
    fun page(page: Libre3HistoricalPage): String =
        "historic page: life counts ${page.startLifeCount}..${page.endLifeCount}, ${page.samples.size} samples"

    /** "clinical record: life count 1234". */
    fun clinical(record: Libre3ClinicalRecord): String = "clinical record: life count ${record.lifeCount}"

    private fun text(cursor: Libre3BackfillCursor): String =
        "${cursor.oldestRequestedLifeCount}/${cursor.nextStepMinutes}"
}
