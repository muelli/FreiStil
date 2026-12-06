// SPDX-License-Identifier: AGPL-3.0-or-later
// WP32b, D87: shows the statistics of one range. The values come from Libre3GlucoseStats.
package io.github.muelli.freistil.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.R
import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    range: Libre3StatsRange,
    data: Libre3StatsData?,
    unit: Libre3GlucoseUnit,
    onRange: (Libre3StatsRange) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The configuration locale is observed. Locale.getDefault() is not.
    val locale = LocalConfiguration.current.locales[0]
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TopRow(onBack)
            RangeChips(range, onRange)
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when {
                    data == null -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    data.readingCount == 0 -> Text(
                        stringResource(R.string.stats_empty),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    else -> Values(data, unit, locale)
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
        Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.titleLarge)
    }
}

// The chips wrap on a narrow screen. Each chip keeps its own label.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RangeChips(range: Libre3StatsRange, onRange: (Libre3StatsRange) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Libre3StatsRange.entries.forEach { item ->
            FilterChip(
                selected = item == range,
                onClick = { onRange(item) },
                label = { Text(stringResource(rangeLabel(item))) },
            )
        }
    }
}

private fun rangeLabel(range: Libre3StatsRange): Int = when (range) {
    Libre3StatsRange.TODAY -> R.string.stats_range_today
    Libre3StatsRange.HOURS_24 -> R.string.stats_range_24h
    Libre3StatsRange.DAYS_7 -> R.string.stats_range_7d
    Libre3StatsRange.DAYS_30 -> R.string.stats_range_30d
    Libre3StatsRange.DAYS_90 -> R.string.stats_range_90d
}

@Composable
private fun Values(data: Libre3StatsData, unit: Libre3GlucoseUnit, locale: Locale) {
    val unitLabel = Libre3GlucoseFormat.label(unit)
    fun glucose(mgdl: Double): String = Libre3GlucoseFormat.format(mgdl.roundToInt(), unit, locale) + " " + unitLabel
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ValueRow(stringResource(R.string.stats_days), number("0.0", data.availableDays, locale))
        ValueRow(stringResource(R.string.stats_readings), number("0", data.readingCount.toDouble(), locale))
        ValueRow(stringResource(R.string.stats_average), glucose(data.averageMgdl))
        ValueRow(stringResource(R.string.stats_median), glucose(data.medianMgdl))
        ValueRow(stringResource(R.string.stats_sd), glucose(data.standardDeviationMgdl))
        ValueRow(stringResource(R.string.stats_cv), number("0.0", data.coefficientOfVariation, locale) + " %")
        val hba1c = Libre3GlucoseStats.hba1cMmolMol(data.gmiPercent)
        ValueRow(
            stringResource(R.string.stats_gmi),
            number("0.0", data.gmiPercent, locale) + " % (" + hba1c + " mmol/mol)",
        )
        Text(
            stringResource(
                R.string.stats_range,
                Libre3GlucoseFormat.format(data.lowMgdl.roundToInt(), unit, locale),
                Libre3GlucoseFormat.format(data.highMgdl.roundToInt(), unit, locale),
                unitLabel,
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        ValueRow(stringResource(R.string.stats_very_high), percent(data.tir.veryHigh, locale))
        ValueRow(stringResource(R.string.stats_high), percent(data.tir.high, locale))
        ValueRow(stringResource(R.string.stats_in_range), percent(data.tir.inRange, locale))
        ValueRow(stringResource(R.string.stats_low), percent(data.tir.low, locale))
        ValueRow(stringResource(R.string.stats_very_low), percent(data.tir.veryLow, locale))
        // The AAPS band is defined in mg/dL. The label stays in mg/dL in every unit.
        ValueRow(stringResource(R.string.stats_tight), percent(data.tightRangePercent, locale))
    }
}

@Composable
private fun ValueRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun percent(value: Double, locale: Locale): String = number("0", value, locale) + " %"

// Half up rounding. The locale sets the decimal separator.
private fun number(pattern: String, value: Double, locale: Locale): String =
    DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale))
        .apply { roundingMode = RoundingMode.HALF_UP }
        .format(value)
