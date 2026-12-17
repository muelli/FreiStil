// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.reminders

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.FreiStilIconButton
import io.github.muelli.freistil.FreiStilTopBar
import io.github.muelli.freistil.R
import io.github.muelli.freistil.RowMenuBox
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
    // Shows Delete in the row menu when set.
    onDelete: ((Libre3Reminder) -> Unit)? = null,
) {
    // The configuration locale is observed.
    val locale = LocalConfiguration.current.locales[0]
    val add = stringResource(R.string.reminders_add)
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FreiStilTopBar(
                title = stringResource(R.string.reminders_title),
                onBack = onBack,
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
                if (reminders.isEmpty()) {
                    Text(stringResource(R.string.reminders_empty), style = MaterialTheme.typography.bodyLarge)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        items(reminders, key = { it.id }) { reminder ->
                            ReminderRow(
                                reminder = reminder,
                                locale = locale,
                                onOpen = onOpen,
                                onEnabled = onEnabled,
                                onDelete = onDelete?.let { delete -> { delete(reminder) } },
                            )
                        }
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
    onDelete: (() -> Unit)?,
) {
    val defaultTitle = stringResource(R.string.reminder_default_title)
    // Opens on a long press or a right click.
    var menuOpen by remember { mutableStateOf(false) }
    RowMenuBox(
        modifier = Modifier.fillMaxWidth(),
        menuOpen = menuOpen,
        onMenuOpen = { menuOpen = it },
        deleteLabel = stringResource(R.string.reminder_delete),
        onEdit = { onOpen(reminder) },
        onDelete = onDelete,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f)
                    .combinedClickable(onClick = { onOpen(reminder) }, onLongClick = { menuOpen = true })
                    .padding(vertical = 8.dp),
            ) {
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
}

@Composable
// No day means once. All days mean every day.
private fun daysText(days: Set<DayOfWeek>, locale: Locale): String = when {
    days.isEmpty() -> stringResource(R.string.reminder_once)
    days.size == DayOfWeek.entries.size -> stringResource(R.string.reminder_every_day)
    else -> DayOfWeek.entries.filter { it in days }.joinToString(", ") { shortDayName(it, locale) }
}
