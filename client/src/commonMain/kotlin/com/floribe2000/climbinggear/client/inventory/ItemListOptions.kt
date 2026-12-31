package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.inventory.TagIds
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

/** Capital letters do not make a new model. Without brand and model, items with the same name belong together. */
private val GearItem.modelKey: String
    get() {
        val names = listOfNotNull(brand, model).ifEmpty { listOf("", "", name.orEmpty()) }
        return (listOf(category.name) + names).joinToString("\n") { it.trim().lowercase() }
    }

private val byTag =
    compareBy<ItemWithStatus, String>(TagIds.naturalOrder) { it.item.tagId }.thenBy { it.item.createdAt }

/** Items without a next check, for example retired ones, come last. */
private val ItemSort.order: Comparator<ItemWithStatus>
    get() =
        when (this) {
            ItemSort.TAG -> byTag
            ItemSort.NEXT_CHECK -> compareBy<ItemWithStatus, LocalDate?>(nullsLast()) { it.nextCheck }.then(byTag)
        }

/** Long enough that a short tag like 12 does not find every item with these digits in its serial number. */
private const val MIN_SERIAL_QUERY_LENGTH = 4

/** Every word has to occur somewhere, so "petzl a1" finds the Petzl item with the tag A12. */
internal fun GearItem.matches(query: String): Boolean {
    val texts = listOfNotNull(tagId, brand, model, name)
    return query
        .split(' ')
        .filter { it.isNotBlank() }
        .all { word ->
            val searched = if (word.length < MIN_SERIAL_QUERY_LENGTH) texts else texts + manufacturerSerial.orEmpty()
            searched.any { it.contains(word, ignoreCase = true) }
        }
}
