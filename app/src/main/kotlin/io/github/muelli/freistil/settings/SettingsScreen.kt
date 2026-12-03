// SPDX-License-Identifier: AGPL-3.0-or-later
// Settings: glucose unit and log level (D23). One radio row per choice, usable by keyboard.
package io.github.muelli.freistil.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.R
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
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TopRow(onBack)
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
            keyMaterial?.let { KeyMaterialSection(it, onImport) }
            if (onExportReadings != null || onExportLog != null || onShareReadings != null || onShareLog != null) {
                ExportSection(onExportReadings, onExportLog, onShareReadings, onShareLog)
            }
            health?.let { HealthSection(it, onHealthWrite, onHealthShowOthers) }
        }
    }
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

// Each button shows only when its action is set.
@Composable
private fun ExportSection(
    onReadings: (() -> Unit)?,
    onLog: (() -> Unit)?,
    onShareReadings: (() -> Unit)?,
    onShareLog: (() -> Unit)?,
) {
    Text(stringResource(R.string.settings_export), style = MaterialTheme.typography.titleMedium)
    if (onReadings != null) {
        OutlinedButton(onClick = onReadings) { Text(stringResource(R.string.export_readings)) }
    }
    if (onLog != null) {
        OutlinedButton(onClick = onLog) { Text(stringResource(R.string.export_log)) }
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
private fun TopRow(onBack: () -> Unit) {
    val back = stringResource(R.string.back)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
            Text("←", style = MaterialTheme.typography.titleLarge)
        }
        Text(stringResource(R.string.home_settings), style = MaterialTheme.typography.titleLarge)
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
