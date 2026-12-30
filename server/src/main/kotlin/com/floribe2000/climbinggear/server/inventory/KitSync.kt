package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.inventory.KitRules
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncHandler
import com.floribe2000.climbinggear.server.core.sync.SyncWrite

class KitSync : OwnedSyncHandler<Kit>(Kit.ENTITY, Kit.serializer(), KitsTable) {
    override fun isValid(
        write: SyncWrite,
        record: Kit,
        previous: Kit?,
    ): Boolean {
        if (KitRules.problems(record, previous).isNotEmpty()) return false
        val added = record.itemIds - previous?.itemIds.orEmpty().toSet()
        return GearItemsTable.allBelongTo(record.owner, added)
    }
}
