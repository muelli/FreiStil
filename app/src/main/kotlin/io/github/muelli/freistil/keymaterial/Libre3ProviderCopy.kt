// SPDX-License-Identifier: AGPL-3.0-or-later
// Contract written by the lead (WP22b). The worker fills in the body.
package io.github.muelli.freistil.keymaterial

/**
 * Copies the key material from the provider app once per process (D64).
 * [copy] returns null when no copy applies (material present, or no provider).
 * After [Libre3ImportResult.Done], [restart] loads the material in a new process (D35).
 */
class Libre3ProviderCopy(
    private val copy: () -> Libre3ImportResult?,
    private val restart: () -> Unit,
) {
    /**
     * Calls [copy] until it gives a result. A null result allows a later try,
     * for example after the user installs the provider. Thread safe.
     */
    fun check(): Unit = TODO()
}
