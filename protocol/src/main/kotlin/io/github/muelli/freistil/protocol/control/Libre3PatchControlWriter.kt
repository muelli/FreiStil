// SPDX-License-Identifier: AGPL-3.0-or-later
// Interface for the FreiStil transport; it only accepts Libre3PatchControlCommand (rule 9).
package io.github.muelli.freistil.protocol.control

/** Sends one patch-control command to the sensor. The transport implements it. */
fun interface Libre3PatchControlWriter {
    fun writePatchControl(command: Libre3PatchControlCommand)
}
