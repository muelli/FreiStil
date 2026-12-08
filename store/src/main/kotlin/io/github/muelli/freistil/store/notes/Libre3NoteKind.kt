// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.notes

/** The kind of a note. The KDoc of each entry gives the unit of its amount. */
enum class Libre3NoteKind {
    /** Amount in grams of carbohydrate. */
    FOOD,

    /** Amount in units of rapid-acting insulin. */
    RAPID_INSULIN,

    /** Amount in units of long-acting insulin. */
    LONG_INSULIN,

    /** Amount in minutes of exercise. */
    EXERCISE,

    /** Has no amount. */
    NOTE,
}
