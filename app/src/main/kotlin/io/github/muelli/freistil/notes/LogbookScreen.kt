// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.notes

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.FreiStilIconButton
import io.github.muelli.freistil.FreiStilTopBar
import io.github.muelli.freistil.R
import io.github.muelli.freistil.RowMenuBox
import io.github.muelli.freistil.store.notes.Libre3Note
import java.util.Locale

/** Lists the notes in the given order. A date line starts each new day. */
@Composable
fun LogbookScreen(
    notes: List<Libre3Note>,
    onAdd: () -> Unit,
    onOpen: (Libre3Note) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // No back button (D117).
    showBack: Boolean = true,
    // Shows Delete in the row menu when set.
    onDelete: ((Libre3Note) -> Unit)? = null,
) {
    // The configuration locale is observed.
    val locale = LocalConfiguration.current.locales[0]
    val add = stringResource(R.string.logbook_add)
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FreiStilTopBar(
                title = stringResource(R.string.logbook_title),
                onBack = if (showBack) onBack else null,
                actions = {
                    FreiStilIconButton(
                        icon = R.drawable.ic_symbol_add,
                        label = add,
                        onClick = onAdd,
                    )
                },
            )
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (notes.isEmpty()) {
                    Text(stringResource(R.string.logbook_empty), style = MaterialTheme.typography.bodyLarge)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        itemsIndexed(notes) { index, note ->
                            val newDay = index == 0 ||
                                localDay(notes[index - 1].timestampMs) != localDay(note.timestampMs)
                            NoteRow(
                                note = note,
                                newDay = newDay,
                                locale = locale,
                                onOpen = { onOpen(note) },
                                onDelete = onDelete?.let { delete -> { delete(note) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(
    note: Libre3Note,
    newDay: Boolean,
    locale: Locale,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    // Opens on a long press or a right click.
    var menuOpen by remember { mutableStateOf(false) }
    RowMenuBox(
        modifier = Modifier.fillMaxWidth(),
        menuOpen = menuOpen,
        onMenuOpen = { menuOpen = it },
        deleteLabel = stringResource(R.string.note_delete),
        onEdit = onOpen,
        onDelete = onDelete,
    ) {
        NoteRowContent(note, newDay, locale, onOpen = onOpen, onLongClick = { menuOpen = true })
    }
}

@Composable
private fun NoteRowContent(
    note: Libre3Note,
    newDay: Boolean,
    locale: Locale,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onLongClick)
            .padding(vertical = 8.dp),
    ) {
        if (newDay) {
            Text(
                formatDate(note.timestampMs, locale),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(formatTime(note.timestampMs, locale), style = MaterialTheme.typography.bodyLarge)
            Column(modifier = Modifier.weight(1f)) {
                Text(kindLine(note, locale), style = MaterialTheme.typography.bodyLarge)
                if (note.text.isNotEmpty()) {
                    Text(note.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** The kind, then the amount with its unit. A note without an amount shows the kind only. */
@Composable
private fun kindLine(note: Libre3Note, locale: Locale): String {
    val kind = stringResource(kindLabel(note.kind))
    val amount = note.amount
    val unit = amountUnit(note.kind)
    if (amount == null || unit == null) return kind
    return stringResource(R.string.note_row_amount, kind, formatAmount(amount, locale), stringResource(unit))
}
