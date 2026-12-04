// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP28, rule 3). Read-only for the implementing worker.
// The expected numbers come from a separate Python fold over a 36-byte array padded with zero bytes.
package io.github.muelli.freistil.protocol.identity

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class Libre3AccountIdTest {

    @Test
    fun anAccountIdTextIsFoldedLikeJuggluco() {
        assertThat(Libre3AccountId.receiverIdOf("0a1b2c3d-4e5f-6071-8293-a4b5c6d7e8f9")).isEqualTo(0xAA5DA200.toInt())
    }

    @Test
    fun aShortTextIsPaddedWithZeroBytesTo36() {
        // Without the padding the fold of "abc" is 0xF355C740.
        assertThat(Libre3AccountId.receiverIdOf("abc")).isEqualTo(0x431C7440)
    }

    @Test
    fun aTextOf36CharsIsUsedInFull() {
        assertThat(Libre3AccountId.receiverIdOf("x".repeat(36))).isEqualTo(0x71137840)
    }

    @Test
    fun aTextLongerThan36CharsIsRefused() {
        assertThat(Libre3AccountId.receiverIdOf("x".repeat(37))).isNull()
    }

    @Test
    fun spaceAroundTheTextIsIgnored() {
        assertThat(Libre3AccountId.receiverIdOf("  abc\n")).isEqualTo(0x431C7440)
    }

    @Test
    fun aNumberIsUsedAsTheIdItself() {
        assertThat(Libre3AccountId.receiverIdOf("123456789")).isEqualTo(123456789)
        assertThat(Libre3AccountId.receiverIdOf("4294967295")).isEqualTo(-1)
    }

    @Test
    fun aNumberOutsideTheRangeIsRefused() {
        assertThat(Libre3AccountId.receiverIdOf("0")).isNull()
        assertThat(Libre3AccountId.receiverIdOf("4294967296")).isNull()
        assertThat(Libre3AccountId.receiverIdOf("99999999999999999999")).isNull()
    }

    @Test
    fun emptyOrNonAsciiTextIsRefused() {
        assertThat(Libre3AccountId.receiverIdOf("")).isNull()
        assertThat(Libre3AccountId.receiverIdOf("   ")).isNull()
        assertThat(Libre3AccountId.receiverIdOf("äbc")).isNull()
        assertThat(Libre3AccountId.receiverIdOf("a b")).isNull()
    }
}
