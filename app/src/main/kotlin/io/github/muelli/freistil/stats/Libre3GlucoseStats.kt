// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d:ui/src/commonMain/kotlin/app/aaps/ui/compose/stats/AgpStatsData.kt:16-30,40-53,55-81,99-137,138-153,156-164,171-182:
// types renamed; GV input replaced by Libre3StatsPoint; java.time replaces MidnightTime; eA1c dropped.
package io.github.muelli.freistil.stats

import io.github.muelli.freistil.ui.Libre3GlucoseFormat
import io.github.muelli.freistil.ui.Libre3GlucoseUnit
import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Libre3StatsRange {
    TODAY,
    HOURS_24,
    DAYS_7,
    DAYS_30,
    DAYS_90;

    // Start of the window that ends at nowMs. TODAY starts at local midnight.
    fun startTime(nowMs: Long, zone: ZoneId): Long = when (this) {
        TODAY -> Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli()
        HOURS_24 -> nowMs - 24 * HOUR_MS
        DAYS_7 -> nowMs - 7 * DAY_MS
        DAYS_30 -> nowMs - 30 * DAY_MS
        DAYS_90 -> nowMs - 90 * DAY_MS
    }
}

// One usable stored reading. The caller passes only rows that hold a value.
data class Libre3StatsPoint(val timestampMs: Long, val mgdl: Double)

data class Libre3TirBreakdown(
    val veryLow: Double = 0.0,
    val low: Double = 0.0,
    val inRange: Double = 0.0,
    val high: Double = 0.0,
    val veryHigh: Double = 0.0
)

data class Libre3StatsData(
    val lowMgdl: Double,
    val highMgdl: Double,
    val readingCount: Int = 0,
    val availableDays: Double = 0.0,
    val averageMgdl: Double = 0.0,
    val medianMgdl: Double = 0.0,
    val standardDeviationMgdl: Double = 0.0,
    val coefficientOfVariation: Double = 0.0,
    val gmiPercent: Double = 0.0,
    val tightRangePercent: Double = 0.0,
    val tir: Libre3TirBreakdown = Libre3TirBreakdown(),
    val hourlyPercentiles: List<Libre3HourlyPercentile> = emptyList(),
    val days: List<Libre3StatsDay> = emptyList(),
    // Oldest first (WP46b).
    val lowEvents: List<Libre3LowEpisode> = emptyList(),
    val veryLowEvents: List<Libre3LowEpisode> = emptyList(),
    val activePercent: Int? = null
)

// Source 40-47.
data class Libre3HourlyPercentile(
    val hour: Int,
    val p10Mgdl: Double,
    val p25Mgdl: Double,
    val medianMgdl: Double,
    val p75Mgdl: Double,
    val p90Mgdl: Double
)

// Source 49-53.
data class Libre3AgpYAxis(
    val minimumMgdl: Double,
    val maximumMgdl: Double,
    val ticksMgdl: List<Double>
)

object Libre3GlucoseStats {

    fun calculate(points: List<Libre3StatsPoint>, lowMgdl: Double, highMgdl: Double): Libre3StatsData {
        // Readings below MIN_VALID_BG do not count (source 104).
        val valid = points.filter { it.mgdl >= MIN_VALID_BG }.sortedBy { it.timestampMs }
        if (valid.isEmpty()) return Libre3StatsData(lowMgdl, highMgdl)

        val values = valid.map { it.mgdl }
        val sorted = values.sorted()
        val average = values.average()
        // Population standard deviation (source 110).
        val standardDeviation = sqrt(values.sumOf { value -> (value - average) * (value - average) } / values.size)
        // Only gaps within the cadence limits count as sampling interval (source 111-113).
        val gaps = valid.zipWithNext { first, second -> second.timestampMs - first.timestampMs }
            .filter { it in MIN_CADENCE_MS..MAX_CADENCE_MS }
            .sorted()
        val cadence = gaps.getOrNull(gaps.size / 2) ?: DEFAULT_CADENCE_MS
        // Available days is the smaller of sampled time and covered span (source 115-116, 123).
        val sampleDays = valid.size * cadence.toDouble() / DAY_MS
        val spanDays = (valid.last().timestampMs - valid.first().timestampMs + cadence).toDouble() / DAY_MS

        return Libre3StatsData(
            lowMgdl = lowMgdl,
            highMgdl = highMgdl,
            readingCount = valid.size,
            availableDays = minOf(sampleDays, spanDays),
            averageMgdl = average,
            medianMgdl = percentile(sorted, 0.5),
            standardDeviationMgdl = standardDeviation,
            coefficientOfVariation = standardDeviation / average * 100.0,
            // GMI formula (source 129).
            gmiPercent = 3.31 + 0.02392 * average,
            tightRangePercent = percentage(values.count { it in TIGHT_LOW_MGDL..TIGHT_HIGH_MGDL }, values.size),
            // Time-in-range bands (source 132-136).
            tir = Libre3TirBreakdown(
                veryLow = percentage(values.count { it < minOf(VERY_LOW_MGDL, lowMgdl) }, values.size),
                low = percentage(values.count { it >= VERY_LOW_MGDL && it < lowMgdl }, values.size),
                inRange = percentage(values.count { it in lowMgdl..highMgdl }, values.size),
                high = percentage(values.count { it > highMgdl && it <= VERY_HIGH_MGDL }, values.size),
                veryHigh = percentage(values.count { it > maxOf(VERY_HIGH_MGDL, highMgdl) }, values.size)
            )
        )
    }

    // DCCT/NGSP percent to IFCC mmol/mol, whole number (source 171).
    fun hba1cMmolMol(percent: Double): Int = ((percent - 2.15) * 10.929).roundToInt()

    // Hourly percentiles, grouped by local hour of the zone (source 138-153).
    fun hourlyPercentiles(points: List<Libre3StatsPoint>, zone: ZoneId): List<Libre3HourlyPercentile> {
        // As in calculate (source 104).
        val valid = points.filter { it.mgdl >= MIN_VALID_BG }
        return valid
            .groupBy { Instant.ofEpochMilli(it.timestampMs).atZone(zone).hour }
            .entries
            .sortedBy { it.key }
            .map { (hour, readingsForHour) ->
                val hourlyValues = readingsForHour.map { it.mgdl }.sorted()
                Libre3HourlyPercentile(
                    hour = hour,
                    p10Mgdl = percentile(hourlyValues, 0.10),
                    p25Mgdl = percentile(hourlyValues, 0.25),
                    medianMgdl = percentile(hourlyValues, 0.50),
                    p75Mgdl = percentile(hourlyValues, 0.75),
                    p90Mgdl = percentile(hourlyValues, 0.90)
                )
            }
    }

    // Y axis with five ticks, rounded to whole steps (source 55-81).
    fun agpYAxis(highestMgdl: Double, unit: Libre3GlucoseUnit): Libre3AgpYAxis {
        val minimumMgdl = AGP_MIN_MGDL
        return when (unit) {
            Libre3GlucoseUnit.MGDL -> {
                // Axis top is a multiple of 50 mg/dL, at least 100 (source 59).
                val initialMaximumMgdl = ceil(highestMgdl / 50.0).coerceAtLeast(2.0) * 50.0
                // Tick step is a multiple of 10 mg/dL, at least 10 (source 60).
                val tickStepMgdl = (ceil((initialMaximumMgdl - minimumMgdl) / 40.0) * 10.0).coerceAtLeast(10.0)
                val maximumMgdl = minimumMgdl + tickStepMgdl * 4
                Libre3AgpYAxis(
                    minimumMgdl = minimumMgdl,
                    maximumMgdl = maximumMgdl,
                    ticksMgdl = (0..4).map { index -> maximumMgdl - tickStepMgdl * index }
                )
            }

            Libre3GlucoseUnit.MMOL -> {
                // Floor to a whole mmol/L (source 70).
                val minimumMmol = floor(minimumMgdl * MGDL_TO_MMOLL)
                // Ceil to a whole mmol/L (source 71).
                val highestMmol = ceil(highestMgdl * MGDL_TO_MMOLL)
                // Tick step is a whole mmol/L, at least 1 (source 72).
                val tickStepMmol = ceil((highestMmol - minimumMmol) / 4.0).coerceAtLeast(1.0)
                // Four steps up (source 73).
                val maximumMmol = minimumMmol + tickStepMmol * 4
                Libre3AgpYAxis(
                    minimumMgdl = minimumMmol * Libre3GlucoseFormat.MMOLL_TO_MGDL,
                    maximumMgdl = maximumMmol * Libre3GlucoseFormat.MMOLL_TO_MGDL,
                    ticksMgdl = (0..4).map { index ->
                        (maximumMmol - tickStepMmol * index) * Libre3GlucoseFormat.MMOLL_TO_MGDL
                    }
                )
            }
        }
    }
}

// Linear interpolation between the two nearest ranks (source 156-162).
private fun percentile(sorted: List<Double>, fraction: Double): Double {
    val position = fraction * sorted.lastIndex
    val lower = position.toInt()
    val upper = (lower + 1).coerceAtMost(sorted.lastIndex)
    val weight = position - lower
    return sorted[lower] + (sorted[upper] - sorted[lower]) * weight
}

private fun percentage(count: Int, total: Int): Double = count * 100.0 / total

// Constants of the source at lines 173-182.
private const val MIN_VALID_BG = 39.0
private const val VERY_LOW_MGDL = 54.0
private const val VERY_HIGH_MGDL = 250.0
private const val TIGHT_LOW_MGDL = 70.0
private const val TIGHT_HIGH_MGDL = 140.0
private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DEFAULT_CADENCE_MS = 5 * MINUTE_MS
private const val MIN_CADENCE_MS = MINUTE_MS
private const val MAX_CADENCE_MS = 30 * MINUTE_MS
private const val DAY_MS = 24L * 60L * 60L * 1000L
// Lowest AGP tick (source 56).
private const val AGP_MIN_MGDL = 40.0
// AndroidAPS-pr5446@1d4cb5d Constants.kt:11
private val MGDL_TO_MMOLL = 1 / Libre3GlucoseFormat.MMOLL_TO_MGDL
