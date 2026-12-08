// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.BackArrow
import io.github.muelli.freistil.R
import io.github.muelli.freistil.store.reminders.Libre3Reminder
import io.github.muelli.freistil.store.reminders.Libre3ReminderSchedule
import java.time.DayOfWeek

// Default time of a new reminder.
private const val NEW_MINUTE = 8 * 60

/**
 * Edits a new reminder or an existing one. A new reminder has id 0. The delete button is
 * shown only for an existing reminder. A reminder without days fires once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorScreen(
    reminder: Libre3Reminder?,
    onSave: (Libre3Reminder) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The configuration locale is observed.
    val locale = LocalConfiguration.current.locales[0]
    var draft by rememberSaveable(stateSaver = Libre3ReminderDraftSaver) {
        mutableStateOf(reminder ?: Libre3Reminder(0L, "", NEW_MINUTE, DayOfWeek.entries.toSet(), true))
    }
    // The error shows after the first Save press.
    var attempted by rememberSaveable { mutableStateOf(false) }
    // Check the trimmed label.
    val candidate = draft.copy(label = draft.label.trim())
    val valid = Libre3ReminderSchedule.isValid(candidate)
    val back = stringResource(R.string.back)
    val earlierHour = stringResource(R.string.reminder_earlier_hour)
    val laterHour = stringResource(R.string.reminder_later_hour)
    val earlierMinutes = stringResource(R.string.reminder_earlier_minutes)
    val laterMinutes = stringResource(R.string.reminder_later_minutes)
    val errorText: @Composable () -> Unit = { Text(stringResource(R.string.reminder_label_invalid)) }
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
                    stringResource(if (reminder == null) R.string.reminder_new_title else R.string.reminder_edit_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            val labelError = attempted && !valid
            OutlinedTextField(
                value = draft.label,
                onValueChange = { draft = draft.copy(label = it) },
                label = { Text(stringResource(R.string.reminder_label)) },
                singleLine = true,
                isError = labelError,
                supportingText = if (labelError) errorText else null,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(
                    onClick = { draft = draft.copy(minuteOfDay = shiftMinuteOfDay(draft.minuteOfDay, -60)) },
                    modifier = Modifier.semantics { contentDescription = earlierHour },
                ) {
                    Text("«", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(
                    onClick = { draft = draft.copy(minuteOfDay = shiftMinuteOfDay(draft.minuteOfDay, -5)) },
                    modifier = Modifier.semantics { contentDescription = earlierMinutes },
                ) {
                    Text("‹", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    formatMinuteOfDay(draft.minuteOfDay, locale),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                IconButton(
                    onClick = { draft = draft.copy(minuteOfDay = shiftMinuteOfDay(draft.minuteOfDay, 5)) },
                    modifier = Modifier.semantics { contentDescription = laterMinutes },
                ) {
                    Text("›", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(
                    onClick = { draft = draft.copy(minuteOfDay = shiftMinuteOfDay(draft.minuteOfDay, 60)) },
                    modifier = Modifier.semantics { contentDescription = laterHour },
                ) {
                    Text("»", style = MaterialTheme.typography.titleLarge)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day in draft.days,
                        onClick = {
                            draft = draft.copy(
                                days = if (day in draft.days) draft.days - day else draft.days + day,
                            )
                        },
                        label = { Text(shortDayName(day, locale)) },
                    )
                }
            }
            if (draft.days.isEmpty()) {
                Text(stringResource(R.string.reminder_once_hint), style = MaterialTheme.typography.bodyLarge)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    attempted = true
                    if (valid) onSave(candidate)
                }) {
                    Text(stringResource(R.string.reminder_save))
                }
                if (reminder != null) {
                    OutlinedButton(onClick = { onDelete(reminder.id) }) {
                        Text(stringResource(R.string.reminder_delete))
                    }
                }
            }
        }
    }
}
