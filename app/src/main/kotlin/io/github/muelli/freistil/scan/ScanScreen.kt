// SPDX-License-Identifier: AGPL-3.0-or-later
// D47: an error shows its code only. The warnings stay on screen in every state.
package io.github.muelli.freistil.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.R

/** Draws the scan screen. The state is computed before this call. */
@Composable
fun ScanScreen(
    state: Libre3ScanState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onImport: (() -> Unit)? = null,
) {
    val error = state is Libre3ScanState.Failed || state == Libre3ScanState.KeyMaterialMissing
    val stateColor = if (error) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TopRow(onBack)
            Text(stringResource(R.string.scan_warning_new), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.scan_warning_takeover), style = MaterialTheme.typography.bodyLarge)
            Text(stateText(state), style = MaterialTheme.typography.titleMedium, color = stateColor)
            if (state == Libre3ScanState.KeyMaterialMissing && onImport != null) {
                OutlinedButton(onClick = onImport) { Text(stringResource(R.string.import_key_material)) }
            }
        }
    }
}

@Composable
private fun TopRow(onBack: () -> Unit) {
    val back = stringResource(R.string.back)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
            Text("←", style = MaterialTheme.typography.titleLarge)
        }
        Text(stringResource(R.string.scan_title), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun stateText(state: Libre3ScanState): String {
    val id = Libre3ScanMessages.textFor(state)
    val code = (state as? Libre3ScanState.Failed)?.sensorCode
    return if (id == R.string.scan_error_refused_code && code != null) {
        stringResource(id, Libre3ScanMessages.codeText(code))
    } else {
        stringResource(id)
    }
}
