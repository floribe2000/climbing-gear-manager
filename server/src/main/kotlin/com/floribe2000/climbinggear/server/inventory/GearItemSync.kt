package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncHandler
import com.floribe2000.climbinggear.server.core.sync.StoredRecord
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import com.floribe2000.climbinggear.server.core.sync.isStorable
import com.floribe2000.climbinggear.server.gearconfig.api.Materials
import com.floribe2000.climbinggear.server.inventory.api.GearItems
import kotlinx.datetime.LocalDate

class GearItemSync(
    private val materials: Materials,
) : OwnedSyncHandler<GearItem>(GearItem.ENTITY, GearItem.serializer(), GearItemsTable),
    GearItems {
    override fun isValid(
        write: SyncWrite,
        record: GearItem,
        previous: GearItem?,
    ): Boolean =
        GearItemRules.problems(record).isEmpty() &&
            hasStorableDates(record) &&
            (record.materialId == previous?.materialId || materials.exists(record.materialId))

    private fun hasStorableDates(item: GearItem) =
        listOfNotNull(item.purchaseDate, item.manufactureDate, item.firstUseDate, item.retiredAt)
            .all { it.isStorable }

    override fun ownerOf(itemId: String): OwnerRef? = table.find(itemId)?.record?.owner

    override fun setLastInspectionDate(
        write: SyncWrite,
        itemId: String,
        date: LocalDate?,
    ) {
        val item = table.find(itemId)?.record ?: return
        if (item.lastInspectionDate == date) return
        val stamp = write.stamp(entity, itemId, item.updatedAt)
        val changed = item.copy(lastInspectionDate = date, updatedAt = stamp.updatedAt)
        table.update(StoredRecord(changed, stamp.serverSeq))
    }
}
