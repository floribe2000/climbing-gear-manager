package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.contract.inventory.dates
import com.floribe2000.climbinggear.contract.inventory.materialIds
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncHandler
import com.floribe2000.climbinggear.server.core.sync.StoredRecord
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import com.floribe2000.climbinggear.server.core.sync.isStorable
import com.floribe2000.climbinggear.server.gearconfig.api.Materials
import com.floribe2000.climbinggear.server.inventory.api.GearItems

class GearItemSync(
    private val materials: Materials,
) : OwnedSyncHandler<GearItem>(GearItem.ENTITY, GearItem.serializer(), GearItemsTable),
    GearItems {
    override fun isValid(
        write: SyncWrite,
        record: GearItem,
        previous: GearItem?,
    ): Boolean =
        GearItemRules.problems(record, write.today, previous).isEmpty() &&
            record.dates.all { it.isStorable } &&
            // The database cannot check the materials of the parts, because they are inside of JSON.
            (record.materialIds - previous?.materialIds.orEmpty()).all(materials::exists)

    override fun ownerOf(itemId: String): OwnerRef? = table.find(itemId)?.record?.owner

    override fun anyBelongsToOthers(
        owner: OwnerRef,
        itemIds: Collection<String>,
    ): Boolean = GearItemsTable.anyBelongsToOthers(owner, itemIds)

    override fun change(
        write: SyncWrite,
        itemId: String,
        change: (GearItem) -> GearItem,
    ) {
        val item = table.find(itemId)?.record?.takeIf { it.deletedAt == null } ?: return
        val changed = change(item)
        if (changed == item) return
        val stamp = write.stamp(entity, itemId, item.updatedAt)
        table.update(StoredRecord(changed.copy(updatedAt = stamp.updatedAt), stamp.serverSeq))
    }
}
