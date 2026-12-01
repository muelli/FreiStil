// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.crypto

import io.github.muelli.freistil.protocol.crypto.firstpair.Libre3FirstPairTables

/** Tells if this build can do a first pairing now, and which key-material files are missing. */
object Libre3KeyMaterialCheck {
    /** Names of missing files, without duplicates; empty when all are present. Never cached. */
    fun missing(): List<String> {
        val scalar = Libre3KeyMaterial.STATIC_SCALAR
        val scalarMissing = if (Libre3KeyMaterial.source.has(scalar)) emptyList() else listOf(scalar)
        return (Libre3RuntimeTables.missingTables() + Libre3FirstPairTables.missing() + scalarMissing).distinct()
    }

    /** True when nothing is missing and the phone certificate is usable. */
    fun firstPairAvailable(): Boolean = missing().isEmpty() && Libre3PhoneCert.bundled() != null
}
