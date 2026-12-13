// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// AgpChart adapted from AndroidAPS-pr5446@1d4cb5d:ui/src/commonMain/kotlin/app/aaps/ui/compose/stats/AGPStats.kt:112-257: theme colours, sizes, strings and formatter replaced.
// WP32b, D87: shows the statistics of one range. The values come from Libre3GlucoseStats.
package io.github.muelli.freistil.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.muelli.freistil.BackArrow
import io.github.muelli.freistil.R
import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

// Scale in mg/dL (WP46a).
private const val DAILY_MIN_MGDL = 40.0
private const val DAILY_TOP_MGDL = 300.0
private const val DAILY_HEADROOM_MGDL = 20.0
private const val HOUR_MS = 3_600_000L

@Composable
fun StatsScreen(
    range: Libre3StatsRange,
    data: Libre3StatsData?,
    unit: Libre3GlucoseUnit,
    onRange: (Libre3StatsRange) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // Off in the desktop panes.
    showBack: Boolean = true,
) {
    // The configuration locale is observed. Locale.getDefault() is not.
    val locale = LocalConfiguration.current.locales[0]
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TopRow(onBack, showBack)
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
private fun TopRow(onBack: () -> Unit, showBack: Boolean) {
    val back = stringResource(R.string.back)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (showBack) {
            IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
                BackArrow()
            }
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
        data.activePercent?.let { ValueRow(stringResource(R.string.stats_active), percent(it.toDouble(), locale)) }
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
        EventRow(R.string.stats_low_events, Libre3LowEvents.LOW_MGDL, data.lowEvents, unit, locale)
        EventRow(R.string.stats_very_low_events, Libre3LowEvents.VERY_LOW_MGDL, data.veryLowEvents, unit, locale)
        // The AAPS band is defined in mg/dL. The label stays in mg/dL in every unit.
        ValueRow(stringResource(R.string.stats_tight), percent(data.tightRangePercent, locale))
        if (data.lowEvents.isNotEmpty()) {
            LowEventList(data.lowEvents, locale)
        }
        if (data.hourlyPercentiles.isNotEmpty()) {
            AgpChart(data, unit, locale)
        }
        if (data.days.isNotEmpty()) {
            DailyGraphs(data, locale)
        }
    }
}

@Composable
private fun EventRow(
    labelRes: Int,
    levelMgdl: Double,
    events: List<Libre3LowEpisode>,
    unit: Libre3GlucoseUnit,
    locale: Locale,
) {
    val level = Libre3GlucoseFormat.format(levelMgdl.roundToInt(), unit, locale)
    val value = if (events.isEmpty()) {
        "0"
    } else {
        // Mean length in whole minutes.
        val averageMinutes = events.map { it.minutes }.average().roundToInt()
        stringResource(R.string.stats_events_value, events.size, averageMinutes)
    }
    val below = stringResource(R.string.stats_events_below, level, Libre3GlucoseFormat.label(unit))
    // The level has its own short line. A long label then breaks only between words.
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(labelRes), style = MaterialTheme.typography.bodyLarge)
            Text(below, style = MaterialTheme.typography.bodySmall)
        }
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

// Keeps the list short.
private const val RECENT_EVENTS = 20

@Composable
private fun LowEventList(events: List<Libre3LowEpisode>, locale: Locale) {
    val format = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(ZoneId.systemDefault())
    Text(stringResource(R.string.stats_events_title), style = MaterialTheme.typography.titleSmall)
    events.takeLast(RECENT_EVENTS).asReversed().forEach { event ->
        val start = format.format(Instant.ofEpochMilli(event.startMs))
        Text(
            stringResource(R.string.stats_event_item, start, event.minutes),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun DailyGraphs(data: Libre3StatsData, locale: Locale) {
    // One graph per local day, newest first. A day without points shows a text (D109).
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    Text(stringResource(R.string.stats_daily_title), style = MaterialTheme.typography.titleSmall)
    data.days.forEach { day ->
        Text(dateFormat.format(day.date), style = MaterialTheme.typography.labelLarge)
        if (day.points.isEmpty()) {
            Text(
                stringResource(R.string.stats_no_data),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            DayCurve(day, data)
        }
    }
}

@Composable
private fun DayCurve(day: Libre3StatsDay, data: Libre3StatsData) {
    val bandColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val dotColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val chartDescription = stringResource(R.string.graph_description)
    // The day ends at the next local midnight, so a DST day is 23 or 25 hours.
    val endMs = day.date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val topMgdl = max(DAILY_TOP_MGDL, day.points.maxOf { it.mgdl } + DAILY_HEADROOM_MGDL)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .semantics { contentDescription = chartDescription },
    ) {
        val spanMs = (endMs - day.startMs).toFloat()
        fun xPosition(ms: Long): Float = size.width * (ms - day.startMs) / spanMs
        fun yPosition(valueMgdl: Double): Float =
            size.height * (1f - ((valueMgdl - DAILY_MIN_MGDL) / (topMgdl - DAILY_MIN_MGDL)).toFloat())

        // Draw the band first.
        val bandTop = yPosition(data.highMgdl)
        drawRect(bandColor, topLeft = Offset(0f, bandTop), size = Size(size.width, yPosition(data.lowMgdl) - bandTop))
        for (hour in 6..18 step 6) {
            val x = xPosition(day.startMs + hour * HOUR_MS)
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        }
        val radius = 1.5.dp.toPx()
        day.points.forEach { point ->
            drawCircle(dotColor, radius, Offset(xPosition(point.timestampMs), yPosition(point.mgdl)))
        }
    }
}

@Composable
private fun AgpChart(data: Libre3StatsData, unit: Libre3GlucoseUnit, locale: Locale) {
    val unitLabel = Libre3GlucoseFormat.label(unit)
    fun tick(mgdl: Double): String = Libre3GlucoseFormat.format(mgdl.roundToInt(), unit, locale)
    val wideBandColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val narrowBandColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
    val medianColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val lowColor = MaterialTheme.colorScheme.error
    val tightHighColor = MaterialTheme.colorScheme.secondary
    val highColor = MaterialTheme.colorScheme.tertiary
    // Source 120.
    val tightHighMgdl = 140.0
    val percentiles = data.hourlyPercentiles
    // Source 122: the highest value is the higher of high and the top p90.
    val highestValue = maxOf(data.highMgdl, percentiles.maxOfOrNull { it.p90Mgdl } ?: data.highMgdl)
    // Source 123: the y axis comes from the shared helper.
    val yAxis = Libre3GlucoseStats.agpYAxis(highestValue, unit)
    val chartDescription = stringResource(R.string.stats_agp_title)
    // FreiStil size.
    val chartHeight = 180.dp
    val axisWidth = 40.dp
    val strokeWidth = 2.dp

    Text(stringResource(R.string.stats_agp_title), style = MaterialTheme.typography.titleSmall)
    Text(
        text = unitLabel,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(chartHeight)
                .semantics { contentDescription = chartDescription },
        ) {
            val stroke = strokeWidth.toPx()
            // Source 146.
            val gridWidth = stroke / 2f
            val dash = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx()))
            fun yPosition(valueMgdl: Double): Float =
                size.height * (1f - ((valueMgdl - yAxis.minimumMgdl) / (yAxis.maximumMgdl - yAxis.minimumMgdl)).toFloat())

            fun xPosition(hour: Int): Float = size.width * hour / 24f

            // Source 153-156.
            repeat(5) { index ->
                val y = size.height * index / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = gridWidth)
            }
            // Source 157.
            for (hour in 0..21 step 3) {
                val x = xPosition(hour)
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = gridWidth, pathEffect = dash)
            }

            fun drawThreshold(valueMgdl: Double, color: Color) {
                if (valueMgdl !in yAxis.minimumMgdl..yAxis.maximumMgdl) return
                val y = yPosition(valueMgdl)
                drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke, pathEffect = dash)
            }

            // Source 168-170.
            drawThreshold(data.lowMgdl, lowColor)
            drawThreshold(tightHighMgdl, tightHighColor)
            drawThreshold(data.highMgdl, highColor)

            fun drawBand(
                lower: (Libre3HourlyPercentile) -> Double,
                upper: (Libre3HourlyPercentile) -> Double,
                color: Color,
            ) {
                val path = Path()
                percentiles.forEachIndexed { index, point ->
                    val x = xPosition(point.hour)
                    val y = yPosition(upper(point))
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                percentiles.asReversed().forEach { point ->
                    path.lineTo(xPosition(point.hour), yPosition(lower(point)))
                }
                path.close()
                drawPath(path, color)
            }

            // Source 190-191: the wide band first, then the narrow band on top.
            drawBand(Libre3HourlyPercentile::p10Mgdl, Libre3HourlyPercentile::p90Mgdl, wideBandColor)
            drawBand(Libre3HourlyPercentile::p25Mgdl, Libre3HourlyPercentile::p75Mgdl, narrowBandColor)
            // Source 192-198.
            val medianPath = Path()
            percentiles.forEachIndexed { index, point ->
                val x = xPosition(point.hour)
                val y = yPosition(point.medianMgdl)
                if (index == 0) medianPath.moveTo(x, y) else medianPath.lineTo(x, y)
            }
            drawPath(medianPath, medianColor, style = Stroke(width = stroke, cap = StrokeCap.Round))
            // Source 199-208.
            if (percentiles.size == 1) {
                val point = percentiles.single()
                drawLine(
                    narrowBandColor,
                    Offset(xPosition(point.hour), yPosition(point.p10Mgdl)),
                    Offset(xPosition(point.hour), yPosition(point.p90Mgdl)),
                    strokeWidth = stroke,
                )
                drawCircle(medianColor, radius = stroke, center = Offset(xPosition(point.hour), yPosition(point.medianMgdl)))
            }
        }
        Column(
            modifier = Modifier.width(axisWidth).height(chartHeight),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            yAxis.ticksMgdl.forEach { value ->
                Text(
                    tick(value),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    // Hour labels (source 224-236).
    Row(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.weight(1f)) {
            for (hour in 0..21 step 3) {
                Text(
                    hour.toString(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(axisWidth + 8.dp))
    }
    // Source 237-244.
    val legend = listOf(
        stringResource(R.string.stats_agp_10_90) to wideBandColor,
        stringResource(R.string.stats_agp_25_75) to narrowBandColor,
        stringResource(R.string.stats_median) to medianColor,
        tick(data.lowMgdl) + " " + unitLabel to lowColor,
        tick(tightHighMgdl) + " " + unitLabel to tightHighColor,
        tick(data.highMgdl) + " " + unitLabel to highColor,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        legend.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(modifier = Modifier.size(12.dp), shape = CircleShape, color = color) {}
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

private fun percent(value: Double, locale: Locale): String = number("0", value, locale) + " %"

// Half up rounding. The locale sets the decimal separator.
private fun number(pattern: String, value: Double, locale: Locale): String =
    DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale))
        .apply { roundingMode = RoundingMode.HALF_UP }
        .format(value)
