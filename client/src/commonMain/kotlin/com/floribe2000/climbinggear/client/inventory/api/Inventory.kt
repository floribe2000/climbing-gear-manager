package com.floribe2000.climbinggear.client.inventory.api

import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.GearItem
import kotlinx.coroutines.flow.Flow

/** What other slices may do with the items of the user. */
interface Inventory {
    /** All items that are not deleted. `lastInspectionDate` includes inspections that are not synchronised yet. */
    fun items(): Flow<List<GearItem>>

    /** One item, or null if it does not exist or has been deleted. */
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
