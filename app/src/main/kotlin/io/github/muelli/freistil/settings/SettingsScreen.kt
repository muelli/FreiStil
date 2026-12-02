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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
            if (onExportReadings != null || onExportLog != null) {
                ExportSection(onExportReadings, onExportLog)
            }
        }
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
private fun ExportSection(onReadings: (() -> Unit)?, onLog: (() -> Unit)?) {
    Text(stringResource(R.string.settings_export), style = MaterialTheme.typography.titleMedium)
    if (onReadings != null) {
        OutlinedButton(onClick = onReadings) { Text(stringResource(R.string.export_readings)) }
    }
    if (onLog != null) {
        OutlinedButton(onClick = onLog) { Text(stringResource(R.string.export_log)) }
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
