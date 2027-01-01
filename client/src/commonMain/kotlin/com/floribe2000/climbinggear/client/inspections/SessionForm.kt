package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.itemsByTag
import com.floribe2000.climbinggear.client.inventory.api.matches
import com.floribe2000.climbinggear.client.inventory.api.modelKey
import com.floribe2000.climbinggear.contract.inspections.SessionRules
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

/**
 * What the user has entered to start a session.
 *
 * @property title null as long as the user has not changed the suggested one
 */
@Serializable
internal data class SessionForm(
    val title: String? = null,
    val notes: String = "",
    val itemIds: Set<String> = emptySet(),
) {
    val isTitleMissing: Boolean get() = title?.isBlank() == true
    val hasTooManyItems: Boolean get() = itemIds.size > SessionRules.MAX_ITEMS
    val isValid: Boolean get() = !isTitleMissing && !hasTooManyItems && itemIds.isNotEmpty()

    fun toggle(itemId: String): SessionForm =
        copy(itemIds = if (itemId in itemIds) itemIds - itemId else itemIds + itemId)
}

/**
 * Which items are offered for a session. This only helps to find them, what counts is what the user selects.
 *
 * @property isDueOnly only items whose next check is overdue, due soon, or not known
 */
internal data class SessionFilter(
    val query: String = "",
    val category: Category? = null,
    val kitId: String? = null,
    val isDueOnly: Boolean = false,
) {
    /** @param dueUntil a check that is due until this day counts as due */
    fun select(
        items: List<ItemWithStatus>,
        kits: List<Kit>,
        dueUntil: LocalDate,
    ): List<ItemWithStatus> {
        val kitItems = kits.find { it.id == kitId }?.itemIds?.toSet()
        return items.filter { row ->
            (category == null || row.item.category == category) &&
                (kitItems == null || row.item.id in kitItems) &&
                (!isDueOnly || !row.isNextCheckCertain || row.nextCheck?.let { it <= dueUntil } != false) &&
                row.item.matches(query)
        }
    }
}

internal fun dueUntil(
    today: LocalDate,
    dueSoonWindowDays: Int,
): LocalDate = today.plus(dueSoonWindowDays, DateTimeUnit.DAY)

/** Identical items come one after the other, because the user looks for the same things on them. */
internal val itemsByModel: Comparator<ItemWithStatus> =
    compareBy<ItemWithStatus>({ it.item.category }, { it.item.modelKey }).then(itemsByTag)
