// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/commonMain/kotlin/app/aaps/plugins/libre3/Libre3GlucoseSample.kt
// Mechanical port: app.aaps.plugins.libre3 renamed to io.github.muelli.freistil.protocol; em-dashes made hyphens; nothing else changed.
package io.github.muelli.freistil.protocol

/**
 * One real time glucose reading from the native session.
 *
 * [lifeCount] is the sensor life counter in minutes. It is the sensor's own clock, so it is used
 * for de-duplication together with the sample time.
 */
data class Libre3GlucoseSample(
    val mgdl: Double,
    val timestampMs: Long,
    val lifeCount: Int,
    val trendArrowRaw: String? = null,
    val rateOfChangeMgdlPerMin: Double? = null,
)
