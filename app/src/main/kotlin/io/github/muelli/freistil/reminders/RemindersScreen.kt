// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.reminders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import java.time.DayOfWeek
import java.util.Locale

/** Lists the reminders in the given order. Each switch turns one reminder on or off. */
@Composable
fun RemindersScreen(
    reminders: List<Libre3Reminder>,
    onAdd: () -> Unit,
    onOpen: (Libre3Reminder) -> Unit,
    onEnabled: (Libre3Reminder, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The configuration locale is observed.
    val locale = LocalConfiguration.current.locales[0]
    val back = stringResource(R.string.back)
    val add = stringResource(R.string.reminders_add)
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
                    BackArrow()
                }
                Text(
                    stringResource(R.string.reminders_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onAdd, modifier = Modifier.semantics { contentDescription = add }) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }
            if (reminders.isEmpty()) {
                Text(stringResource(R.string.reminders_empty), style = MaterialTheme.typography.bodyLarge)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(reminders, key = { it.id }) { reminder ->
                        ReminderRow(reminder, locale, onOpen, onEnabled)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderRow(
    reminder: Libre3Reminder,
    locale: Locale,
    onOpen: (Libre3Reminder) -> Unit,
    onEnabled: (Libre3Reminder, Boolean) -> Unit,
) {
    val defaultTitle = stringResource(R.string.reminder_default_title)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f).clickable { onOpen(reminder) }.padding(vertical = 8.dp)) {
            Text(reminder.label.ifBlank { defaultTitle }, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(
                    R.string.reminder_time_days,
                    formatMinuteOfDay(reminder.minuteOfDay, locale),
                    daysText(reminder.days, locale),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = reminder.enabled, onCheckedChange = { onEnabled(reminder, it) })
    }
}

@Composable
// No day means once. All days mean every day.
private fun daysText(days: Set<DayOfWeek>, locale: Locale): String = when {
    days.isEmpty() -> stringResource(R.string.reminder_once)
    days.size == DayOfWeek.entries.size -> stringResource(R.string.reminder_every_day)
    else -> DayOfWeek.entries.filter { it in days }.joinToString(", ") { shortDayName(it, locale) }
}
