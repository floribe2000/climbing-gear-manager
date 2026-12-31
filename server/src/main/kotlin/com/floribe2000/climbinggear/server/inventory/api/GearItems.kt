package com.floribe2000.climbinggear.server.inventory.api

import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.server.core.sync.SyncWrite

/** What other slices may do with items. All functions need a running transaction. */
interface GearItems {
    /** Null if there is no such item. Deleted items still have an owner. */
    fun ownerOf(itemId: String): OwnerRef?

    /** Items that do not exist belong to nobody. */
    fun anyBelongsToOthers(
        owner: OwnerRef,
        itemIds: Collection<String>,
    ): Boolean

    /** Stores the item as [change] returns it. If that is the same as before, clients do not pull it again. */
    fun change(
        write: SyncWrite,
        itemId: String,
        change: (GearItem) -> GearItem,
    )
}
