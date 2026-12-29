package com.floribe2000.climbinggear.server.inventory.api

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import kotlinx.datetime.LocalDate

/** What other slices may do with items. All functions need a running transaction. */
interface GearItems {
    /** Null if there is no such item. Deleted items still have an owner. */
    fun ownerOf(itemId: String): OwnerRef?

    /** Does nothing if the item has this date already, so that clients do not pull it again for no reason. */
    fun setLastInspectionDate(
        write: SyncWrite,
        itemId: String,
        date: LocalDate?,
    )
}
