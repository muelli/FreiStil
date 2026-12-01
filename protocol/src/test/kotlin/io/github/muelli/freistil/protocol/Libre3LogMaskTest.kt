// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/commonTest/kotlin/app/aaps/plugins/libre3/Libre3LogMaskTest.kt
// Mechanical port: app.aaps.plugins.libre3 renamed to io.github.muelli.freistil.protocol; em-dashes made hyphens; nothing else changed. Read-only.
package io.github.muelli.freistil.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Serials and Bluetooth addresses are cut down before they reach `AndroidAPS.log`, which users
 * send to other people. Only the last few characters may stay.
 */
class Libre3LogMaskTest {

    @Test
    fun macKeepsOnlyTheLastFiveCharacters() {
        assertEquals("***EE:FF", Libre3LogMask.mac("AA:BB:CC:DD:EE:FF"))
    }

    @Test
    fun macIsUpperCasedAndTrimmedLikeTheArbiterKey() {
        assertEquals("***EE:FF", Libre3LogMask.mac(" aa:bb:cc:dd:ee:ff "))
    }

    @Test
    fun serialKeepsOnlyTheLastFourCharacters() {
        val masked = Libre3LogMask.serial("0D00012AB")
        assertEquals("***12AB", masked)
        assertFalse(masked.contains("0D000"))
    }

    @Test
    fun aValueTooShortToCutIsHiddenWhole() {
        assertEquals("***", Libre3LogMask.serial("1234"))
        assertEquals("***", Libre3LogMask.mac("EE:FF"))
    }

    @Test
    fun aMissingValueSaysNone() {
        assertEquals("none", Libre3LogMask.serial(null))
        assertEquals("none", Libre3LogMask.serial(""))
        assertEquals("none", Libre3LogMask.mac(null))
        assertEquals("none", Libre3LogMask.mac("  "))
    }
}
