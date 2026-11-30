// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ProtocolModuleTest {
    @Test
    fun moduleIsOnTheTestClasspath() {
        assertThat(Protocol.MODULE).isEqualTo("protocol")
    }
}
