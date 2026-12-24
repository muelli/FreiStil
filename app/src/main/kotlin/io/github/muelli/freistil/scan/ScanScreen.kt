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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.FreiStilTopBar
import io.github.muelli.freistil.R

/** Draws the scan screen. The state is computed before this call. */
@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class) // LoadingIndicator is experimental. D117.
fun ScanScreen(
    state: Libre3ScanState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onImport: (() -> Unit)? = null,
    // Only without an ID.
    onSetAccount: (() -> Unit)? = null,
) {
    val error = state is Libre3ScanState.Failed || state == Libre3ScanState.KeyMaterialMissing
    val stateColor = if (error) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FreiStilTopBar(
                title = stringResource(R.string.scan_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.scan_warning_new), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.scan_warning_takeover), style = MaterialTheme.typography.bodyLarge)
                // After a stored sensor, a new ID does not help.
                if (onSetAccount != null && state != Libre3ScanState.Done) AccountHint(onSetAccount)
                if (state == Libre3ScanState.Waiting) {
                    LoadingIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                Text(stateText(state), style = MaterialTheme.typography.titleMedium, color = stateColor)
                if (state == Libre3ScanState.KeyMaterialMissing && onImport != null) {
                    OutlinedButton(onClick = onImport) { Text(stringResource(R.string.import_key_material)) }
                }
            }
        }
    }
}

@Composable
// The risk, then a link.
private fun AccountHint(onSetAccount: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The text says the same.
            Icon(painterResource(R.drawable.ic_symbol_info), contentDescription = null)
            Text(stringResource(R.string.scan_account_hint), style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(
            onClick = onSetAccount,
            modifier = Modifier.align(Alignment.End).padding(end = 8.dp, bottom = 4.dp),
        ) { Text(stringResource(R.string.scan_account_set)) }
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
