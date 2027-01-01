package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.itemsByTag
import com.floribe2000.climbinggear.client.inventory.api.matches
import com.floribe2000.climbinggear.client.inventory.api.modelKey
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

enum class ItemSort { TAG, NEXT_CHECK }

/**
 * Which items the list shows, and how.
 *
 * @property clubId the club whose items these are for, or null for the user's own ones
 * @property query words that have to occur somewhere in the item
 * @property category null for all, like [status] and [kitId]
 * @property isGrouped shows items of the same model as one row that can be opened
 * @property openGroups the [ItemGroup.key] of every opened row
 */
@Serializable
data class ItemListOptions(
    val clubId: String? = null,
    val query: String = "",
    val category: Category? = null,
    val status: DerivedStatus? = null,
    val kitId: String? = null,
    val sort: ItemSort = ItemSort.TAG,
    val isGrouped: Boolean = false,
    val openGroups: Set<String> = emptySet(),
) {
    /** The items that fit, in the chosen order. A kit that is not one of [kits] has been deleted and is ignored. */
    fun select(
        items: List<ItemWithStatus>,
        kits: List<Kit> = emptyList(),
    ): List<ItemWithStatus> {
        val kitItems = kits.find { it.id == kitId }?.itemIds?.toSet()
        return items.filter { accepts(it) && (kitItems == null || it.item.id in kitItems) }.sortedWith(sort.order)
    }

    private fun accepts(row: ItemWithStatus) =
        (category == null || row.item.category == category) &&
            (status == null || status in row.shownStatuses) &&
            row.item.matches(query)
}

/** Items of the same model, for example 12 identical quickdraws. Never empty. */
data class ItemGroup(
    val items: List<ItemWithStatus>,
) {
    /** The same for all items of the group and different for every group. */
    val key: String get() = items.first().item.modelKey

    val shownStatuses: Set<DerivedStatus> get() = items.combinedStatuses()
}

/** Keeps the order: a group is where its first item was. */
internal fun List<ItemWithStatus>.groupedByModel(): List<ItemGroup> =
    groupBy { it.item.modelKey }.values.map(::ItemGroup)

/** Items without a next check, for example retired ones, come last. */
private val ItemSort.order: Comparator<ItemWithStatus>
    get() =
        when (this) {
            ItemSort.TAG -> itemsByTag
            ItemSort.NEXT_CHECK -> compareBy<ItemWithStatus, LocalDate?>(nullsLast()) { it.nextCheck }.then(itemsByTag)
        }
