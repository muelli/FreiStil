// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.BackArrow
import io.github.muelli.freistil.R
import io.github.muelli.freistil.store.notes.Libre3Note
import io.github.muelli.freistil.store.notes.Libre3NoteKind

/** The time moves in steps of this length. */
private const val STEP_MS = 15 * 60_000L

/**
 * Edits a new note or an existing one. A new note starts at [nowMs] with no amount.
 * The delete button is shown only for an existing note. The later step stops at [nowMs]
 * because a note is not dated in the future.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    note: Libre3Note?,
    nowMs: Long,
    onSave: (Libre3Note) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The configuration locale is observed.
    val locale = LocalConfiguration.current.locales[0]
    var kind by rememberSaveable { mutableStateOf(note?.kind ?: Libre3NoteKind.FOOD) }
    var amountText by rememberSaveable {
        mutableStateOf(note?.amount?.let { formatAmount(it, locale) } ?: "")
    }
    var text by rememberSaveable { mutableStateOf(note?.text ?: "") }
    var timestampMs by rememberSaveable { mutableLongStateOf(note?.timestampMs ?: nowMs) }
    // The error shows after the first Save press.
    var attempted by rememberSaveable { mutableStateOf(false) }
    val amountValid = kind == Libre3NoteKind.NOTE || Libre3NoteAmount.isValid(amountText)
    val back = stringResource(R.string.back)
    val earlier = stringResource(R.string.note_earlier)
    val later = stringResource(R.string.note_later)
    val errorText: @Composable () -> Unit = { Text(stringResource(R.string.note_amount_invalid)) }
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
                    BackArrow()
                }
                Text(
                    stringResource(if (note == null) R.string.note_new_title else R.string.note_edit_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Libre3NoteKind.entries.forEach { item ->
                    FilterChip(
                        selected = item == kind,
                        onClick = { kind = item },
                        label = { Text(stringResource(kindLabel(item))) },
                    )
                }
            }
            amountLabel(kind)?.let { label ->
                val amountError = attempted && !amountValid
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(label)) },
                    singleLine = true,
                    isError = amountError,
                    supportingText = if (amountError) errorText else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.note_text)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(
                    onClick = { timestampMs -= STEP_MS },
                    modifier = Modifier.semantics { contentDescription = earlier },
                ) {
                    Text("‹", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    stringResource(
                        R.string.note_time_line,
                        formatDate(timestampMs, locale),
                        formatTime(timestampMs, locale),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                IconButton(
                    onClick = { timestampMs = minOf(timestampMs + STEP_MS, nowMs) },
                    enabled = timestampMs < nowMs,
                    modifier = Modifier.semantics { contentDescription = later },
                ) {
                    Text("›", style = MaterialTheme.typography.titleLarge)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    attempted = true
                    if (amountValid) {
                        onSave(
                            Libre3Note(
                                id = note?.id ?: 0L,
                                timestampMs = timestampMs,
                                kind = kind,
                                amount = if (kind == Libre3NoteKind.NOTE) null else Libre3NoteAmount.parse(amountText),
                                text = text.trim(),
                            ),
                        )
                    }
                }) {
                    Text(stringResource(R.string.note_save))
                }
                if (note != null) {
                    OutlinedButton(onClick = { onDelete(note.id) }) {
                        Text(stringResource(R.string.note_delete))
                    }
                }
            }
        }
    }
}
