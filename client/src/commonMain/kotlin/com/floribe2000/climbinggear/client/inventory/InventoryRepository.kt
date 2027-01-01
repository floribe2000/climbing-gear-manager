package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.sync.Outbox
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.inspections.api.InspectionDates
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

class InventoryRepository(
    private val dao: GearItemDao,
    private val inspectionDates: InspectionDates,
    private val inventories: Inventories,
    private val outbox: Outbox,
    private val transactions: LocalTransactions,
) : Inventory {
    override fun items(): Flow<List<GearItem>> =
        combine(allItems(), inventories.chosen) { items, owner -> items.filter { it.owner == owner } }

    override fun allItems(): Flow<List<GearItem>> =
        combine(dao.all(), inspectionDates.lastInspectionDates()) { items, dates ->
            items.map { it.toItem(lastInspectionDate = dates[it.id]) }
        }

    override fun item(id: String): Flow<GearItem?> =
        allItems().map { items -> items.find { it.id == id } }.distinctUntilChanged()

    override suspend fun find(id: String): GearItem? = dao.find(id)?.toItem(inspectionDates.lastInspectionDate(id))

    /** Stores all [items] or none. */
    suspend fun add(items: List<GearItem>) =
        transactions.write {
            items.forEach { item ->
                dao.save(item.toEntity(serverUpdatedAt = null))
                outbox.create(GearItem.ENTITY, GearItem.serializer(), item)
            }
        }

    /** Changes an item and sends the changed fields. Returns false if the item does not exist any more. */
    suspend fun update(
        id: String,
        change: (GearItem) -> GearItem,
    ): Boolean =
        transactions.write {
            val entity = dao.find(id) ?: return@write false
            val before = entity.toItem(inspectionDates.lastInspectionDate(id))
            val after = change(before)
            dao.save(after.toEntity(entity.serverUpdatedAt))
            outbox.update(GearItem.ENTITY, GearItem.serializer(), before, after, entity.serverUpdatedAt)
            true
        }

    /**
     * Stores the part with [partId] as an item of its own. Returns false if it does not belong to the item [from] any
     * more, for example because another device has done the same.
     *
     * The server gets the new item first, so that the part cannot get lost if the connection breaks in between.
     */
    suspend fun separate(
        partId: String,
        from: String,
        item: GearItem,
    ): Boolean =
        transactions.write {
            val exists = find(from)?.parts.orEmpty().any { it.id == partId }
            if (!exists) return@write false
            add(listOf(item))
            update(from) { it.withoutPart(partId) }
        }

    override suspend fun applyInspection(
        inspection: Inspection,
        others: List<Inspection>,
    ) = transactions.write {
        val entity = dao.find(inspection.itemId) ?: return@write
        val item = entity.toItem(inspectionDates.lastInspectionDate(entity.id))
        dao.save(InspectionRules.apply(item, inspection, others).toEntity(entity.serverUpdatedAt))
    }

    suspend fun delete(id: String) =
        transactions.write {
            val entity = dao.find(id) ?: return@write
            dao.remove(id)
            outbox.delete(GearItem.ENTITY, id, entity.serverUpdatedAt)
        }
}

class GearItemSyncHandler(
    private val dao: GearItemDao,
) : SyncHandler<GearItem>(GearItem.ENTITY, GearItem.serializer()) {
    override suspend fun save(record: GearItem) = dao.save(record.toEntity(serverUpdatedAt = record.updatedAt))

    override suspend fun localIds(owner: OwnerRef): List<String> = dao.ids(owner.type, owner.id)

    override suspend fun remove(id: String) = dao.remove(id)

    override suspend fun confirm(
        id: String,
        updatedAt: Instant,
    ) = dao.confirm(id, updatedAt)
}
