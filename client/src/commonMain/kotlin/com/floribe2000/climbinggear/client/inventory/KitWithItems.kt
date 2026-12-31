package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** @property items in the order of the kit, without those that have been deleted */
data class KitWithItems(
    val kit: Kit,
    val items: List<ItemWithStatus>,
) {
    /** What needs attention before the kit is used. Retired items only count if there are no others. */
    val shownStatuses: Set<DerivedStatus>
        get() = items.filter { it.item.condition != Condition.RETIRED }.ifEmpty { items }.combinedStatuses()
}

internal fun kitsWithItems(
    kits: Flow<List<Kit>>,
    items: Flow<List<ItemWithStatus>>,
): Flow<List<KitWithItems>> =
    combine(kits, items) { allKits, allItems ->
        val itemsById = allItems.associateBy { it.item.id }
        allKits.map { kit -> KitWithItems(kit, kit.itemIds.mapNotNull(itemsById::get)) }
    }
