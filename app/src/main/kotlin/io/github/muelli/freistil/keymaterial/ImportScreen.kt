// SPDX-License-Identifier: AGPL-3.0-or-later
// The import screen for key material (D52). One text per state of the import.
package io.github.muelli.freistil.keymaterial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.BackArrow
import io.github.muelli.freistil.R

// Lists at most this many file names.
private const val NAMES_SHOWN = 3

/** Draws the import screen. The state comes from the caller. */
@Composable
fun ImportScreen(
    state: Libre3ImportState,
    onChoose: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (state is Libre3ImportState.Failed || state == Libre3ImportState.Unreadable) {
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
            Text(stringResource(R.string.import_explain), style = MaterialTheme.typography.bodyLarge)
            Text(stateText(state), style = MaterialTheme.typography.titleMedium, color = color)
            val canChoose = state !is Libre3ImportState.Checking && state != Libre3ImportState.Done
            if (canChoose) {
                Button(onClick = onChoose) { Text(stringResource(R.string.import_choose)) }
            }
            if (state == Libre3ImportState.Done) {
                Button(onClick = onRestart) { Text(stringResource(R.string.import_restart)) }
            }
        }
    }
}

@Composable
private fun TopRow(onBack: () -> Unit) {
    val back = stringResource(R.string.back)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
            BackArrow()
        }
        Text(stringResource(R.string.settings_key_material), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun stateText(state: Libre3ImportState): String = when (state) {
    is Libre3ImportState.Idle -> stringResource(
        if (state.imported) R.string.import_state_imported else R.string.import_state_missing,
    )
    Libre3ImportState.Checking -> stringResource(R.string.import_checking)
    Libre3ImportState.Done -> stringResource(R.string.import_done)
    Libre3ImportState.Unreadable -> stringResource(R.string.import_unreadable)
    is Libre3ImportState.Failed -> failureText(state.result)
}

@Composable
private fun failureText(result: Libre3ImportResult): String = when (result) {
    Libre3ImportResult.NotAZip -> stringResource(R.string.import_not_zip)
    Libre3ImportResult.TooLarge -> stringResource(R.string.import_too_large)
    Libre3ImportResult.Done -> stringResource(R.string.import_done)
    is Libre3ImportResult.Missing -> stringResource(R.string.import_missing, result.names.size, names(result.names))
    is Libre3ImportResult.Mismatch -> stringResource(R.string.import_mismatch, result.names.size, names(result.names))
}

@Composable
private fun names(list: List<String>): String {
    val shown = list.take(NAMES_SHOWN).joinToString(", ")
    return if (list.size > NAMES_SHOWN) stringResource(R.string.import_names_more, shown) else shown
}
