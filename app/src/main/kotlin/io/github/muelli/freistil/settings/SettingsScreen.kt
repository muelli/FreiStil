// SPDX-License-Identifier: AGPL-3.0-or-later
// Settings: glucose unit and log level (D23). One radio row per choice, usable by keyboard.
package io.github.muelli.freistil.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.FreiStilTopBar
import io.github.muelli.freistil.R
import io.github.muelli.freistil.alarm.Libre3AlarmConfig
import io.github.muelli.freistil.alarm.Libre3AlarmTestSound
import io.github.muelli.freistil.alarm.Libre3AlarmLimits
import io.github.muelli.freistil.broadcast.Libre3BroadcastChoice
import io.github.muelli.freistil.health.Libre3HealthAvailability
import io.github.muelli.freistil.keymaterial.Libre3KeyMaterialState
import io.github.muelli.freistil.protocol.Libre3LogLevel
import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit

/** Draws the settings screen. The values come from the caller. */
@Composable
fun SettingsScreen(
    unit: Libre3GlucoseUnit,
    logLevel: Libre3LogLevel,
    onUnit: (Libre3GlucoseUnit) -> Unit,
    onLogLevel: (Libre3LogLevel) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    keyMaterial: Libre3KeyMaterialState? = null,
    onImport: (() -> Unit)? = null,
    onExportReadings: (() -> Unit)? = null,
    onExportLog: (() -> Unit)? = null,
    health: Libre3HealthUi? = null,
    onHealthWrite: (Boolean) -> Unit = {},
    onHealthShowOthers: (Boolean) -> Unit = {},
    onShareReadings: (() -> Unit)? = null,
    onShareLog: (() -> Unit)? = null,
    accountId: String? = null,
    onAccountId: (String?) -> Boolean = { true },
    // Scan screen link.
    focusAccount: Boolean = false,
    alarms: Libre3AlarmConfig? = null,
    onAlarms: (Libre3AlarmConfig) -> Boolean = { true },
    onTestSound: ((Libre3AlarmTestSound) -> Unit)? = null,
    broadcast: Libre3BroadcastChoice? = null,
    onBroadcast: (Libre3BroadcastChoice) -> Unit = {},
    targetRange: Libre3TargetRange? = null,
    onTargetRange: (Libre3TargetRange) -> Boolean = { true },
    onExportNotes: (() -> Unit)? = null,
    onReminders: (() -> Unit)? = null,
    dynamicColor: Boolean? = null,
    onDynamicColor: (Boolean) -> Unit = {},
    // No back button (D117).
    showBack: Boolean = true,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FreiStilTopBar(
                title = stringResource(R.string.home_settings),
                onBack = if (showBack) onBack else null,
            )
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.settings_unit), style = MaterialTheme.typography.titleMedium)
                Libre3GlucoseUnit.entries.forEach { choice ->
                    ChoiceRow(
                        label = Libre3GlucoseFormat.label(choice),
                        selected = choice == unit,
                        onClick = { onUnit(choice) },
                    )
                }
                Text(stringResource(R.string.settings_log_level), style = MaterialTheme.typography.titleMedium)
                Libre3LogLevel.entries.forEach { level ->
                    ChoiceRow(
                        label = level.name,
                        selected = level == logLevel,
                        onClick = { onLogLevel(level) },
                    )
                }
                dynamicColor?.let {
                    Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium)
                    SwitchRow(stringResource(R.string.settings_dynamic_color), it, true, onDynamicColor)
                }
                // Before long sections. No scroll for title (D71).
                broadcast?.let { BroadcastSection(it, onBroadcast) }
                alarms?.let { AlarmSection(it, unit, onAlarms) }
                targetRange?.let { TargetSection(it, unit, onTargetRange) }
                onTestSound?.let { AlarmSoundSection(it) }
                keyMaterial?.let { KeyMaterialSection(it, onImport) }
                accountId?.let { AccountSection(it, onAccountId, focusAccount) }
                if (onExportReadings != null || onExportLog != null || onShareReadings != null || onShareLog != null ||
                    onExportNotes != null
                ) {
                    ExportSection(onExportReadings, onExportLog, onShareReadings, onShareLog, onExportNotes)
                }
                // The reminders sit with the export buttons. Without a handler the button is hidden.
                onReminders?.let { OutlinedButton(onClick = it) { Text(stringResource(R.string.reminders_title)) } }
                health?.let { HealthSection(it, onHealthWrite, onHealthShowOthers) }
            }
        }
    }
}

// The switches save at once. The limits save with the button, in the unit the screen shows.
@Composable
private fun AlarmSection(alarms: Libre3AlarmConfig, unit: Libre3GlucoseUnit, onAlarms: (Libre3AlarmConfig) -> Boolean) {
    // The configuration locale is observed. Locale.getDefault() is not.
    val locale = LocalConfiguration.current.locales[0]
    // The last set the store accepted. A refused set does not replace it.
    var current by remember { mutableStateOf(alarms) }
    var invalid by remember { mutableStateOf(false) }
    // The text a field showed when the set was saved. An untouched field keeps the stored value.
    var initialUrgent by remember { mutableStateOf(Libre3GlucoseFormat.format(alarms.urgentLowMgdl, unit, locale)) }
    var initialLow by remember { mutableStateOf(Libre3GlucoseFormat.format(alarms.lowMgdl, unit, locale)) }
    var initialHigh by remember { mutableStateOf(Libre3GlucoseFormat.format(alarms.highMgdl, unit, locale)) }
    var urgentText by remember { mutableStateOf(initialUrgent) }
    var lowText by remember { mutableStateOf(initialLow) }
    var highText by remember { mutableStateOf(initialHigh) }
    var signalText by remember { mutableStateOf(alarms.signalLossMinutes.toString()) }
    fun offer(next: Libre3AlarmConfig): Boolean {
        val accepted = onAlarms(next)
        if (accepted) current = next
        return accepted
    }
    val unitLabel = Libre3GlucoseFormat.label(unit)
    Text(stringResource(R.string.settings_alarms), style = MaterialTheme.typography.titleMedium)
    SwitchRow(stringResource(R.string.settings_alarms_main), current.enabled, true) {
        offer(current.copy(enabled = it))
    }
    Text(stringResource(R.string.settings_alarms_urgent_note), style = MaterialTheme.typography.bodyLarge)
    SwitchRow(stringResource(R.string.settings_alarms_low), current.lowEnabled, current.enabled) {
        offer(current.copy(lowEnabled = it))
    }
    SwitchRow(stringResource(R.string.settings_alarms_high), current.highEnabled, current.enabled) {
        offer(current.copy(highEnabled = it))
    }
    SwitchRow(stringResource(R.string.settings_alarms_signal_loss), current.signalLossEnabled, current.enabled) {
        offer(current.copy(signalLossEnabled = it))
    }
    AlarmField(stringResource(R.string.settings_alarms_urgent_field, unitLabel), urgentText) { urgentText = it }
    AlarmField(stringResource(R.string.settings_alarms_low_field, unitLabel), lowText) { lowText = it }
    AlarmField(stringResource(R.string.settings_alarms_high_field, unitLabel), highText) { highText = it }
    AlarmField(stringResource(R.string.settings_alarms_signal_loss_field), signalText) { signalText = it }
    OutlinedButton(onClick = {
        val urgent = glucoseOf(urgentText, initialUrgent, current.urgentLowMgdl, unit)
        val low = glucoseOf(lowText, initialLow, current.lowMgdl, unit)
        val high = glucoseOf(highText, initialHigh, current.highMgdl, unit)
        val minutes = signalText.trim().toIntOrNull()
        val next = if (urgent != null && low != null && high != null && minutes != null) {
            current.copy(urgentLowMgdl = urgent, lowMgdl = low, highMgdl = high, signalLossMinutes = minutes)
        } else {
            null
        }
        if (next != null && Libre3AlarmLimits.isValid(next) && offer(next)) {
            invalid = false
            initialUrgent = Libre3GlucoseFormat.format(next.urgentLowMgdl, unit, locale)
            initialLow = Libre3GlucoseFormat.format(next.lowMgdl, unit, locale)
            initialHigh = Libre3GlucoseFormat.format(next.highMgdl, unit, locale)
        } else {
            invalid = true
        }
    }) { Text(stringResource(R.string.settings_alarms_save)) }
    if (invalid) {
        Text(stringResource(R.string.settings_alarms_invalid), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
// The target range is apart from the alarm limits (D106). It saves with its button.
private fun TargetSection(target: Libre3TargetRange, unit: Libre3GlucoseUnit, onTarget: (Libre3TargetRange) -> Boolean) {
    val locale = LocalConfiguration.current.locales[0]
    // The last accepted range. A refusal keeps it.
    var current by remember { mutableStateOf(target) }
    var invalid by remember { mutableStateOf(false) }
    // The text a field showed when the range was saved. An untouched field keeps the stored value.
    var initialLow by remember { mutableStateOf(Libre3GlucoseFormat.format(target.lowMgdl, unit, locale)) }
    var initialHigh by remember { mutableStateOf(Libre3GlucoseFormat.format(target.highMgdl, unit, locale)) }
    var lowText by remember { mutableStateOf(initialLow) }
    var highText by remember { mutableStateOf(initialHigh) }
    val unitLabel = Libre3GlucoseFormat.label(unit)
    Text(stringResource(R.string.settings_target), style = MaterialTheme.typography.titleMedium)
    AlarmField(stringResource(R.string.settings_target_low_field, unitLabel), lowText) { lowText = it }
    AlarmField(stringResource(R.string.settings_target_high_field, unitLabel), highText) { highText = it }
    OutlinedButton(onClick = {
        val low = glucoseOf(lowText, initialLow, current.lowMgdl, unit)
        val high = glucoseOf(highText, initialHigh, current.highMgdl, unit)
        val next = if (low != null && high != null) Libre3TargetRange(low, high) else null
        if (next != null && next.isValid && onTarget(next)) {
            current = next
            invalid = false
            initialLow = Libre3GlucoseFormat.format(next.lowMgdl, unit, locale)
            initialHigh = Libre3GlucoseFormat.format(next.highMgdl, unit, locale)
        } else {
            invalid = true
        }
    }) { Text(stringResource(R.string.settings_target_save)) }
    if (invalid) {
        Text(stringResource(R.string.settings_target_invalid), style = MaterialTheme.typography.bodyLarge)
    }
}

// The demo app only. Each button plays one sound. Stop ends both sounds.
@Composable
private fun AlarmSoundSection(onTest: (Libre3AlarmTestSound) -> Unit) {
    Text(stringResource(R.string.settings_alarm_sounds), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.settings_alarm_sounds_text), style = MaterialTheme.typography.bodyLarge)
    OutlinedButton(onClick = { onTest(Libre3AlarmTestSound.URGENT) }) {
        Text(stringResource(R.string.settings_alarm_sound_urgent))
    }
    OutlinedButton(onClick = { onTest(Libre3AlarmTestSound.NORMAL) }) {
        Text(stringResource(R.string.settings_alarm_sound_normal))
    }
    OutlinedButton(onClick = { onTest(Libre3AlarmTestSound.STOP) }) {
        Text(stringResource(R.string.settings_alarm_sound_stop))
    }
}

// An untouched glucose field keeps the stored mg/dL. Its text may round.
private fun glucoseOf(text: String, initial: String, stored: Int, unit: Libre3GlucoseUnit): Int? =
    if (text == initial) stored else Libre3AlarmLimits.parseMgdl(text, unit)

@Composable
private fun AlarmField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

// The switches stay disabled until Health Connect is available. A text says why.
@Composable
private fun HealthSection(state: Libre3HealthUi, onWrite: (Boolean) -> Unit, onShowOthers: (Boolean) -> Unit) {
    val enabled = state.availability == Libre3HealthAvailability.AVAILABLE
    Text(stringResource(R.string.settings_health), style = MaterialTheme.typography.titleMedium)
    when (state.availability) {
        Libre3HealthAvailability.NOT_AVAILABLE ->
            Text(stringResource(R.string.health_not_available), style = MaterialTheme.typography.bodyLarge)
        Libre3HealthAvailability.INSTALL_OR_UPDATE ->
            Text(stringResource(R.string.health_install_or_update), style = MaterialTheme.typography.bodyLarge)
        Libre3HealthAvailability.AVAILABLE -> Unit
    }
    SwitchRow(stringResource(R.string.health_write), state.write, enabled, onWrite)
    SwitchRow(stringResource(R.string.health_show_others), state.showOthers, enabled, onShowOthers)
}

// Each change sends the whole choice. The caller saves it at once (D71).
@Composable
private fun BroadcastSection(choice: Libre3BroadcastChoice, onChange: (Libre3BroadcastChoice) -> Unit) {
    Text(stringResource(R.string.settings_broadcast), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.settings_broadcast_text), style = MaterialTheme.typography.bodyLarge)
    SwitchRow(stringResource(R.string.settings_broadcast_switch), choice.enabled, true) {
        onChange(choice.copy(enabled = it))
    }
    if (choice.apps.isEmpty()) {
        Text(stringResource(R.string.settings_broadcast_none), style = MaterialTheme.typography.bodyLarge)
    }
    choice.apps.forEach { app ->
        CheckRow(app.label, app.packageName in choice.chosen) { ticked ->
            val chosen = if (ticked) choice.chosen + app.packageName else choice.chosen - app.packageName
            onChange(choice.copy(chosen = chosen))
        }
    }
}

// The whole row is the checkbox. The label and the box read as one control.
@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Checkbox(checked = checked, onCheckedChange = null)
    }
}

// The whole row is the switch. The label and the switch read as one control.
@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun KeyMaterialSection(state: Libre3KeyMaterialState, onImport: (() -> Unit)?) {
    Text(stringResource(R.string.settings_key_material), style = MaterialTheme.typography.titleMedium)
    val text = when (state) {
        Libre3KeyMaterialState.BUNDLED -> R.string.settings_key_material_bundled
        Libre3KeyMaterialState.IMPORTED -> R.string.import_state_imported
        Libre3KeyMaterialState.MISSING -> R.string.import_state_missing
    }
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    if (onImport != null) {
        OutlinedButton(onClick = onImport) { Text(stringResource(R.string.import_key_material)) }
    }
}

// The field holds the saved ID. The status says whether the phone sends it.
@Composable
@OptIn(ExperimentalFoundationApi::class) // BringIntoViewRequester.
private fun AccountSection(saved: String, onSave: (String?) -> Boolean, focus: Boolean) {
    val focusRequester = remember { FocusRequester() }
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(focus) {
        if (!focus) return@LaunchedEffect
        focusRequester.requestFocus()
        bringIntoView.bringIntoView()
    }
    var text by remember { mutableStateOf(saved) }
    var inUse by remember { mutableStateOf(saved.isNotEmpty()) }
    var invalid by remember { mutableStateOf(false) }
    Text(stringResource(R.string.settings_account), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.settings_account_text), style = MaterialTheme.typography.bodyLarge)
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(stringResource(R.string.settings_account_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).bringIntoViewRequester(bringIntoView),
    )
    OutlinedButton(onClick = {
        // The store checks the text. A refused text keeps the saved ID.
        val accepted = onSave(text)
        invalid = !accepted
        if (accepted) inUse = text.isNotBlank()
    }) { Text(stringResource(R.string.settings_account_save)) }
    if (invalid) {
        Text(stringResource(R.string.settings_account_invalid), style = MaterialTheme.typography.bodyLarge)
    }
    OutlinedButton(onClick = {
        onSave(null)
        text = ""
        invalid = false
        inUse = false
    }) { Text(stringResource(R.string.settings_account_clear)) }
    val status = if (inUse) R.string.settings_account_in_use else R.string.settings_account_not_in_use
    Text(stringResource(status), style = MaterialTheme.typography.bodyLarge)
}

// Each button shows only when its action is set.
@Composable
private fun ExportSection(
    onReadings: (() -> Unit)?,
    onLog: (() -> Unit)?,
    onShareReadings: (() -> Unit)?,
    onShareLog: (() -> Unit)?,
    onNotes: (() -> Unit)?,
) {
    Text(stringResource(R.string.settings_export), style = MaterialTheme.typography.titleMedium)
    if (onReadings != null) {
        OutlinedButton(onClick = onReadings) { Text(stringResource(R.string.export_readings)) }
    }
    if (onLog != null) {
        OutlinedButton(onClick = onLog) { Text(stringResource(R.string.export_log)) }
    }
    if (onNotes != null) {
        OutlinedButton(onClick = onNotes) { Text(stringResource(R.string.export_notes)) }
    }
    // The share buttons come after the export buttons. They open the share sheet.
    if (onShareReadings != null) {
        OutlinedButton(onClick = onShareReadings) { Text(stringResource(R.string.share_readings)) }
    }
    if (onShareLog != null) {
        OutlinedButton(onClick = onShareLog) { Text(stringResource(R.string.share_log)) }
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
