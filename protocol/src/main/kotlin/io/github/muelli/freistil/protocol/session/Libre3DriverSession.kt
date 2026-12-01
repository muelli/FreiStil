// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.protocol.session

import io.github.muelli.freistil.protocol.crypto.Libre3DataPlaneCrypto
import io.github.muelli.freistil.protocol.parse.Libre3GlucoseFrameAssembler

/** The part of [Libre3BleSession] that the driver uses. Driver tests give a fake. */
interface Libre3DriverSession {
    val glucoseFrames: Libre3GlucoseFrameAssembler
    fun open(firstPairAvailable: Boolean): Libre3BleSession.Result
    fun dataPlaneCrypto(): Libre3DataPlaneCrypto?
    fun close(reason: Libre3DisconnectPolicy.Reason)
}

fun Libre3BleSession.asDriverSession(): Libre3DriverSession {
    val session = this
    return object : Libre3DriverSession {
        override val glucoseFrames: Libre3GlucoseFrameAssembler get() = session.glucoseFrames
        override fun open(firstPairAvailable: Boolean) = session.open(firstPairAvailable)
        override fun dataPlaneCrypto() = session.dataPlaneCrypto()
        override fun close(reason: Libre3DisconnectPolicy.Reason) = session.close(reason)
    }
}
