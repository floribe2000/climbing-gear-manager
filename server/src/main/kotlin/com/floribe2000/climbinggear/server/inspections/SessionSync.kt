package com.floribe2000.climbinggear.server.inspections

import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inspections.SessionRules
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncHandler
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import com.floribe2000.climbinggear.server.core.sync.isStorable
import com.floribe2000.climbinggear.server.inventory.api.GearItems

/** Sessions may only contain items of their owner. Unknown items are accepted, for the same reason as in a kit. */
class SessionSync(
    private val items: GearItems,
) : OwnedSyncHandler<InspectionSession>(InspectionSession.ENTITY, InspectionSession.serializer(), SessionsTable) {
    override fun isValid(
        write: SyncWrite,
        record: InspectionSession,
        previous: InspectionSession?,
    ): Boolean {
        if (SessionRules.problems(record).isNotEmpty()) return false
        val times = listOfNotNull(record.startedAt, record.finishedAt)
        val added = record.itemIds - previous?.itemIds.orEmpty().toSet()
        return times.all { it.isStorable } && !items.anyBelongsToOthers(record.owner, added)
    }
}
