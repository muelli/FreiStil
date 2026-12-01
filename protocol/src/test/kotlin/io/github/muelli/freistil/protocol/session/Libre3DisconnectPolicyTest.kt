// SPDX-FileCopyrightText: AndroidAPS contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from AndroidAPS-pr5446@1d4cb5d:plugins/libre3/src/androidHostTest/kotlin/app/aaps/plugins/libre3/session/Libre3DisconnectPolicyTest.kt
// Mechanical port: app.aaps.plugins.libre3 renamed to io.github.muelli.freistil.protocol; em-dashes made hyphens; nothing else changed. Read-only.
package io.github.muelli.freistil.protocol.session

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * Ending a session must never reach the sensor's command channel. A sensor that is told to stop
 * cannot be started again, so no reason at all may unlock that write.
 */
class Libre3DisconnectPolicyTest {

    @Test
    fun `no reason ever allows a command to be written to the sensor`() {
        for (reason in Libre3DisconnectPolicy.Reason.entries) {
            assertThat(Libre3DisconnectPolicy.mayWriteSensorCommand(reason)).isFalse()
        }
    }

    @Test
    fun `every reason may drop the link, which is the only allowed action`() {
        for (reason in Libre3DisconnectPolicy.Reason.entries) {
            assertThat(Libre3DisconnectPolicy.mayDropLink(reason)).isTrue()
        }
    }
}
