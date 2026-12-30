package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.sync.Outbox
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.inspections.api.InspectionDates
import com.floribe2000.climbinggear.client.inspections.api.Inspections
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlin.time.Instant

/** Separate from the repository, because the inventory needs the dates and the repository needs the inventory. */
class LocalInspectionDates(
    private val dao: InspectionDao,
) : InspectionDates {
    override fun lastInspectionDates(): Flow<Map<String, LocalDate>> =
        dao.lastInspections().map { all -> all.associate { it.itemId to it.lastDate } }

    override suspend fun lastInspectionDate(itemId: String): LocalDate? = dao.lastInspectionDate(itemId)
}

class InspectionRepository(
    private val dao: InspectionDao,
    private val inventory: Inventory,
    private val outbox: Outbox,
    private val transactions: LocalTransactions,
    private val user: UserInfo,
    private val clock: Clock = Clock.System,
) : Inspections {
    override fun inspections(): Flow<List<Inspection>> = dao.all().map { all -> all.map { it.toInspection() } }

    /** The newest one comes first. */
    fun inspectionsOf(itemId: String): Flow<List<Inspection>> =
        dao.ofItem(itemId).map { all -> all.map { it.toInspection() } }

    /** Records that the user has checked the item and found nothing wrong with it. */
    suspend fun markChecked(
        itemId: String,
        date: LocalDate,
        notes: String?,
    ) = transactions.write {
        val item = inventory.find(itemId) ?: return@write
        val inspection = passedInspection(item, date, notes) ?: return@write
        inventory.applyInspection(inspection, others = dao.allOfItem(itemId).map { it.toInspection() })
        dao.save(inspection.toEntity(serverUpdatedAt = null))
        outbox.create(Inspection.ENTITY, Inspection.serializer(), inspection)
    }

    /** Null if the condition of the item comes from a newer app version, which this one cannot judge. */
    private fun passedInspection(
        item: GearItem,
        date: LocalDate,
        notes: String?,
    ): Inspection? {
        val used = item.firstUseDate != null
        val condition = InspectionRules.conditionAfter(InspectionOutcome.PASS, item.condition, used) ?: return null
        val now = clock.now()
        return Inspection(
            id = Ids.new(),
            owner = item.owner,
            itemId = item.id,
            inspectedAt = date,
            inspectorId = user.id,
            outcome = InspectionOutcome.PASS,
            resultingCondition = condition,
            notes = notes?.trim()?.ifEmpty { null },
            createdAt = now,
            updatedAt = now,
        )
    }

    /** Removes an inspection that was recorded by mistake. The condition of the item stays as it is. */
    suspend fun delete(id: String) =
        transactions.write {
            val entity = dao.find(id) ?: return@write
            dao.remove(id)
            outbox.delete(Inspection.ENTITY, id, entity.serverUpdatedAt)
        }
}

class InspectionSyncHandler(
    private val dao: InspectionDao,
) : SyncHandler<Inspection>(Inspection.ENTITY, Inspection.serializer()) {
    override suspend fun save(record: Inspection) = dao.save(record.toEntity(serverUpdatedAt = record.updatedAt))

    override suspend fun localIds(owner: OwnerRef): List<String> = dao.ids(owner.type, owner.id)

    override suspend fun remove(id: String) = dao.remove(id)

    override suspend fun confirm(
        id: String,
        updatedAt: Instant,
    ) = dao.confirm(id, updatedAt)
}
