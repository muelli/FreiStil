// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.readings

/** Writes many rows in one transaction. One transaction per row is too slow for days of rows. Room stays inside this module. */
class Libre3ReadingsWriter internal constructor(private val db: Libre3ReadingsDatabase) {

    val repository = Libre3ReadingRepository(db.readings())

    fun newestLifeCount(serial: String): Int? = db.readings().newestLifeCount(serial)

    fun inTransaction(block: () -> Unit) = db.runInTransaction(block)
}
