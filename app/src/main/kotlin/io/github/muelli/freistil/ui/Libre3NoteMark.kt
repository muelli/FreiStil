// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.ui

import io.github.muelli.freistil.store.notes.Libre3NoteKind

/** A note on the graph. The graph draws it as a small mark at its time. */
data class Libre3NoteMark(val timestampMs: Long, val kind: Libre3NoteKind)
