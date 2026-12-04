// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead (WP14 log of 2026-12-04: the release build logged the renamed class "oc0").
package io.github.muelli.freistil.keymaterial

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Libre3ImportResultLogNameTest {

    @Test
    fun everyResultHasAFixedName() {
        assertThat(Libre3ImportResult.Done.logName()).isEqualTo("Done")
        assertThat(Libre3ImportResult.NotAZip.logName()).isEqualTo("NotAZip")
        assertThat(Libre3ImportResult.TooLarge.logName()).isEqualTo("TooLarge")
        assertThat(Libre3ImportResult.Missing(listOf("a", "b")).logName()).isEqualTo("Missing(2)")
        assertThat(Libre3ImportResult.Mismatch(listOf("a")).logName()).isEqualTo("Mismatch(1)")
    }
}
