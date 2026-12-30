package com.floribe2000.climbinggear.client.inventory.api

import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.GearItem
import kotlinx.coroutines.flow.Flow

/** What other slices may do with the items of the user and of the user's clubs. */
interface Inventory {
    /**
     * The items of the chosen inventory, see `Inventories.chosen`, without deleted ones. `lastInspectionDate` includes
     * inspections that are not synchronised yet.
     */
    fun items(): Flow<List<GearItem>>

    /** Like [items], but of the user and of all clubs together. */
    fun allItems(): Flow<List<GearItem>>

    /** One item from any inventory, or null if it does not exist or has been deleted. */
    fun item(id: String): Flow<GearItem?>

    /** Like [item], but only once. Can be called in a transaction. */
    suspend fun find(id: String): GearItem?

    /**
     * Shows the result of an inspection on the item before the server knows about it.
     *
     * Nothing is sent, because the server does the same as soon as it receives the inspection.
     *
     * @param others the other inspections of the item
     */
    suspend fun applyInspection(
        inspection: Inspection,
        others: List<Inspection>,
    )
}
