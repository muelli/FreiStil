// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.notes

import io.github.muelli.freistil.R
import io.github.muelli.freistil.store.notes.Libre3NoteKind
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Up to three decimals and no trailing zeros. The separator comes from the locale. */
internal fun formatAmount(amount: Double, locale: Locale): String =
    DecimalFormat("0.###", DecimalFormatSymbols.getInstance(locale)).format(amount)

// Clock time in the default zone.
internal fun formatTime(ms: Long, locale: Locale): String =
    DateTimeFormatter.ofPattern("HH:mm", locale).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms))

// Localized date in the default zone.
internal fun formatDate(ms: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(locale)
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(ms))

/** The day of a note in the default zone. Notes of one day share it. */
internal fun localDay(ms: Long): LocalDate =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

internal fun kindLabel(kind: Libre3NoteKind): Int = when (kind) {
    Libre3NoteKind.FOOD -> R.string.note_kind_food
    Libre3NoteKind.RAPID_INSULIN -> R.string.note_kind_rapid
    Libre3NoteKind.LONG_INSULIN -> R.string.note_kind_long
    Libre3NoteKind.EXERCISE -> R.string.note_kind_exercise
    Libre3NoteKind.NOTE -> R.string.note_kind_note
}

/** The unit that the logbook shows after the amount. Null when the kind has no amount. */
internal fun amountUnit(kind: Libre3NoteKind): Int? = when (kind) {
    Libre3NoteKind.FOOD -> R.string.note_unit_grams
    Libre3NoteKind.RAPID_INSULIN, Libre3NoteKind.LONG_INSULIN -> R.string.note_unit_units
    Libre3NoteKind.EXERCISE -> R.string.note_unit_minutes
    Libre3NoteKind.NOTE -> null
}

/** The label of the amount field in the editor. Null when the kind has no amount. */
internal fun amountLabel(kind: Libre3NoteKind): Int? = when (kind) {
    Libre3NoteKind.FOOD -> R.string.note_amount_food
    Libre3NoteKind.RAPID_INSULIN, Libre3NoteKind.LONG_INSULIN -> R.string.note_amount_insulin
    Libre3NoteKind.EXERCISE -> R.string.note_amount_minutes
    Libre3NoteKind.NOTE -> null
}
