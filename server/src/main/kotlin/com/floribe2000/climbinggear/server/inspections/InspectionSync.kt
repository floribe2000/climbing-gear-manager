package com.floribe2000.climbinggear.server.inspections

import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncHandler
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import com.floribe2000.climbinggear.server.core.sync.isStorable
import com.floribe2000.climbinggear.server.inventory.api.GearItems

/** Inspections, including "marked as checked". A new one also updates its item, see [InspectionRules.apply]. */
class InspectionSync(
    private val items: GearItems,
) : OwnedSyncHandler<Inspection>(Inspection.ENTITY, Inspection.serializer(), InspectionsTable) {
    override fun isValid(
        write: SyncWrite,
        record: Inspection,
        previous: Inspection?,
    ): Boolean =
        InspectionRules.problems(record, write.today).isEmpty() &&
            record.sessionId?.let(Ids::isValid) != false &&
            record.inspectedAt.isStorable &&
            (previous != null || isValidStart(write, record))

    /** Checks what cannot change later. Nobody can record an inspection in the name of somebody else. */
    private fun isValidStart(
        write: SyncWrite,
        inspection: Inspection,
    ) = inspection.inspectorId == write.principal.userId && items.ownerOf(inspection.itemId) == inspection.owner

    override fun afterWrite(
        write: SyncWrite,
        record: Inspection,
        previous: Inspection?,
    ) {
        val all = InspectionsTable.ofItem(record.itemId)
        items.change(write, record.itemId) { item ->
            if (previous == null) {
                InspectionRules.apply(item, record, others = all)
            } else {
                // The user may have changed the condition since, so a correction does not touch it.
                item.copy(lastInspectionDate = InspectionRules.lastInspectionDate(all))
            }
        }
    }
}
