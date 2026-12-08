// SPDX-License-Identifier: AGPL-3.0-or-later
// WP42, D105: shows the stored sensor record. No firmware: the store does not keep it.
package io.github.muelli.freistil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.ui.Libre3SensorInfo
import io.github.muelli.freistil.ui.Libre3SensorLife
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun SensorInfoScreen(
    info: Libre3SensorInfo?,
    nowMs: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The configuration locale is observed.
    val locale = LocalConfiguration.current.locales[0]
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TopRow(onBack)
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (info == null) {
                    Text(stringResource(R.string.no_sensor), style = MaterialTheme.typography.bodyLarge)
                } else {
                    Details(info, nowMs, locale)
                }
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
        Text(stringResource(R.string.sensor_info_title), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun Details(info: Libre3SensorInfo, nowMs: Long, locale: Locale) {
    val unknown = stringResource(R.string.sensor_info_unknown)
    // Zero means unknown.
    val wearDays = info.wearMinutes / 1440
    val wear = if (info.wearMinutes > 0) {
        pluralStringResource(R.plurals.sensor_info_wear_days, wearDays, wearDays)
    } else {
        unknown
    }
    val warmup = if (info.warmupMinutes > 0) {
        pluralStringResource(R.plurals.sensor_info_warmup_minutes, info.warmupMinutes, info.warmupMinutes)
    } else {
        unknown
    }
    val type = if (info.plus) R.string.sensor_info_type_plus else R.string.sensor_info_type_libre3
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ValueRow(stringResource(R.string.sensor_info_type), stringResource(type))
        ValueRow(stringResource(R.string.sensor_info_serial), info.serial)
        ValueRow(stringResource(R.string.sensor_info_activated), dateTime(info.activatedAtMs, locale) ?: unknown)
        ValueRow(stringResource(R.string.sensor_info_ends), dateTime(info.endsAtMs, locale) ?: unknown)
        ValueRow(stringResource(R.string.sensor_info_wear), wear)
        ValueRow(stringResource(R.string.sensor_info_warmup), warmup)
        info.endsAtMs?.let {
            Text(
                sensorEndText(Libre3SensorLife.remainingMinutes(it, nowMs)),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun ValueRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

// Local date and time, in the default zone.
private fun dateTime(ms: Long?, locale: Locale): String? = ms?.let {
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(it))
}
