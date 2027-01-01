package com.floribe2000.climbinggear.client.reminders

import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * Something the user is told once.
 *
 * @property date when the check or the replacement is due. After a check it is another one, and the user is told again.
 */
@Serializable
data class Reminder(
    val itemId: String,
    val status: DerivedStatus,
    val date: LocalDate,
)

private val statusesToRemindOf =
    setOf(
        DerivedStatus.RETIRE_DUE,
        DerivedStatus.CHECK_OVERDUE,
        DerivedStatus.RETIRE_DUE_SOON,
        DerivedStatus.CHECK_DUE_SOON,
    )

/** Null if nothing is due, or if the item must not be used anyway. */
internal fun ItemWithStatus.toReminder(): Reminder? =
    status.takeIf { it in statusesToRemindOf }?.let { dateOf(it) }?.let { Reminder(item.id, status, it) }

/**
 * What the user does not have to be told again. Reminders whose date does not apply any more are forgotten, for example
 * after a check.
 *
 * @receiver what the user has been told so far
 */
internal fun Set<Reminder>.stillValid(items: List<ItemWithStatus>): Set<Reminder> {
    val itemsById = items.associateBy { it.item.id }
    return filterTo(mutableSetOf()) { itemsById[it.itemId]?.dateOf(it.status) == it.date }
}

/** Late enough not to wake anybody up, and early enough to take care of it on the same day. */
private val timeOfDay = LocalTime(hour = 9, minute = 0)

/** The user may have travelled to another time zone since the run was planned. */
internal fun isTooEarly(
    now: Instant,
    zone: TimeZone,
): Boolean = now.toLocalDateTime(zone).time < timeOfDay

/** When to look for due items the next time. */
internal fun nextReminderTime(
    now: Instant,
    zone: TimeZone,
): Instant {
    val today = now.toLocalDateTime(zone).date
    return listOf(today, today.plus(1, DateTimeUnit.DAY))
        .map { it.atTime(timeOfDay).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE) }
        .first { it > now }
}
