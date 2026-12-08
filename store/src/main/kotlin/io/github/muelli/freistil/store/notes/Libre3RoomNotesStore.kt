// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.notes

/** Keeps the notes in the Room table "notes". Maps rows to and from [Libre3Note]. */
class Libre3RoomNotesStore(private val dao: Libre3NoteDao) : Libre3NotesStore {

    // Room assigns the id. The id of the given note is not used.
    override fun add(note: Libre3Note): Long = dao.insert(note.toEntity(id = 0L))

    override fun update(note: Libre3Note) = dao.update(note.toEntity(id = note.id))

    override fun delete(id: Long) = dao.delete(id)

    override fun all(): List<Libre3Note> = dao.all().map { it.toModel() }

    override fun between(fromMs: Long, toMs: Long): List<Libre3Note> =
        dao.between(fromMs, toMs).map { it.toModel() }

    private fun Libre3Note.toEntity(id: Long) = Libre3NoteEntity(id, timestampMs, kind, amount, text)

    private fun Libre3NoteEntity.toModel() = Libre3Note(id, timestampMs, kind, amount, text)
}
