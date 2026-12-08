// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.notes

/** Reads the amount that the user types in the note editor. */
object Libre3NoteAmount {
    // Digits with an optional decimal point or comma.
    private val NUMBER = Regex("""\d+([.,]\d*)?|[.,]\d+""")

    /** The largest amount that a note can hold. */
    private const val MAX = 1000.0

    /** Returns the amount. Null for an empty or malformed text. The range is not checked. */
    fun parse(text: String): Double? {
        val trimmed = text.trim()
        if (!NUMBER.matches(trimmed)) return null
        return trimmed.replace(',', '.').toDouble()
    }

    /** An empty text is valid. It means that the note has no amount. */
    fun isValid(text: String): Boolean {
        if (text.isBlank()) return true
        val amount = parse(text) ?: return false
        return amount > 0.0 && amount <= MAX
    }
}
