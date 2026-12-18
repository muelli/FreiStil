// SPDX-License-Identifier: AGPL-3.0-or-later
// The rationale screen that Health Connect opens (D69). It says what FreiStil writes and reads.
package io.github.muelli.freistil.health

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.FreiStilTheme
import io.github.muelli.freistil.R
import io.github.muelli.freistil.protocol.Libre3Log
import io.github.muelli.freistil.settings.Libre3Settings

class Libre3HealthPrivacyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Icons by theme.
        enableEdgeToEdge()
        val dynamicColor = Libre3Settings(this).dynamicColor
        setContent {
            FreiStilTheme(dynamicColor = dynamicColor) {
                PrivacyScreen(onMore = { openNotice() })
            }
        }
    }

    // Opens the full notice in a browser. Without a browser, nothing else happens.
    private fun openNotice() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Libre3Log.w("privacy notice: no browser")
        }
    }

    companion object {
        const val PRIVACY_URL = "https://github.com/muelli/FreiStil/blob/main/docs/PRIVACY.md"
    }
}

@Composable
private fun PrivacyScreen(onMore: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.health_privacy_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.health_privacy_write), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.health_privacy_read), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.health_privacy_local), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onMore) { Text(stringResource(R.string.health_privacy_more)) }
        }
    }
}
