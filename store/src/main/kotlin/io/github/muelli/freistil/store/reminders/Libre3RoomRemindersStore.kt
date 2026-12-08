// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store.reminders

import java.time.DayOfWeek

/** Keeps the reminders in the Room table "reminders". Maps rows to and from [Libre3Reminder]. */
class Libre3RoomRemindersStore(private val dao: Libre3ReminderDao) : Libre3RemindersStore {

    // Room assigns the id. The id of the given reminder is not used.
    override fun add(reminder: Libre3Reminder): Long = dao.insert(reminder.toEntity(id = 0L))

    override fun update(reminder: Libre3Reminder) = dao.update(reminder.toEntity(id = reminder.id))

    override fun delete(id: Long) = dao.delete(id)

    override fun get(id: Long): Libre3Reminder? = dao.get(id)?.toModel()

    override fun all(): List<Libre3Reminder> = dao.all().map { it.toModel() }

    private fun Libre3Reminder.toEntity(id: Long) =
        Libre3ReminderEntity(id, label, minuteOfDay, toMask(days), enabled)

    private fun Libre3ReminderEntity.toModel() =
        Libre3Reminder(id, label, minuteOfDay, fromMask(days), enabled)

    private fun toMask(days: Set<DayOfWeek>): Int =
        days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

    private fun fromMask(mask: Int): Set<DayOfWeek> =
        DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()
}
