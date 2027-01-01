package com.floribe2000.climbinggear.client.reminders

import com.floribe2000.climbinggear.client.clubs.api.ClubInventory
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.statusesByUrgency
import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.reminders_check_due_soon
import com.floribe2000.climbinggear.client.resources.reminders_check_due_soon_on
import com.floribe2000.climbinggear.client.resources.reminders_check_overdue
import com.floribe2000.climbinggear.client.resources.reminders_check_overdue_on
import com.floribe2000.climbinggear.client.resources.reminders_notice_title
import com.floribe2000.climbinggear.client.resources.reminders_or_earlier
import com.floribe2000.climbinggear.client.resources.reminders_retire_due
import com.floribe2000.climbinggear.client.resources.reminders_retire_due_on
import com.floribe2000.climbinggear.client.resources.reminders_retire_due_soon
import com.floribe2000.climbinggear.client.resources.reminders_retire_due_soon_on
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** @property on for a single item, with its date */
private class StatusText(
    val count: PluralStringResource,
    val on: StringResource,
)

private val texts =
    mapOf(
        DerivedStatus.RETIRE_DUE to StatusText(Res.plurals.reminders_retire_due, Res.string.reminders_retire_due_on),
        DerivedStatus.CHECK_OVERDUE to
            StatusText(Res.plurals.reminders_check_overdue, Res.string.reminders_check_overdue_on),
        DerivedStatus.RETIRE_DUE_SOON to
            StatusText(Res.plurals.reminders_retire_due_soon, Res.string.reminders_retire_due_soon_on),
        DerivedStatus.CHECK_DUE_SOON to
            StatusText(Res.plurals.reminders_check_due_soon, Res.string.reminders_check_due_soon_on),
    )

/**
 * @param items everything that is due in one inventory, at least one item
 * @param club null for the user's own gear
 */
internal suspend fun notice(
    items: List<ItemWithStatus>,
    club: ClubInventory?,
): Notice {
    val single = items.singleOrNull()
    val byStatus = items.groupBy { it.status }.toList().sortedBy { (status) -> statusesByUrgency.indexOf(status) }
    return Notice(
        clubId =
            items
                .first()
                .item.owner.clubId,
        clubName = club?.name,
        title = single?.item?.shortTitle() ?: getString(Res.string.reminders_notice_title),
        text =
            single?.text()
                ?: byStatus
                    .map { (status, same) -> getPluralString(texts.getValue(status).count, same.size, same.size) }
                    .joinToString(", "),
        target =
            single?.let { ReminderTarget.Item(it.item.id) }
                // With more than one status a filter would hide something that the notification mentions.
                ?: ReminderTarget.Dashboard(
                    byStatus.singleOrNull()?.first,
                    items
                        .first()
                        .item.owner.clubId,
                ),
    )
}

private suspend fun ItemWithStatus.text(): String {
    val isReplacement = status == DerivedStatus.RETIRE_DUE || status == DerivedStatus.RETIRE_DUE_SOON
    val isCertain = if (isReplacement) isRetireByCertain else isNextCheckCertain
    val date = formatDate(dateOf(status)!!)
    val text =
        getString(
            texts.getValue(status).on,
            if (isCertain) date else getString(Res.string.reminders_or_earlier, date),
        )
    return partToReplace?.takeIf { isReplacement }?.let { "${it.name}: $text" } ?: text
}

private fun GearItem.shortTitle() =
    listOfNotNull(tagId, name ?: listOfNotNull(brand, model).joinToString(" ").ifEmpty { null }).joinToString(" ")
