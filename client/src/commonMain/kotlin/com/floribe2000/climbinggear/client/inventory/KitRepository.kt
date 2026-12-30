package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.sync.Outbox
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.inventory.api.Kits
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

class KitRepository(
    private val dao: KitDao,
    private val inventories: Inventories,
    private val outbox: Outbox,
    private val transactions: LocalTransactions,
) : Kits {
    /** The kits of the chosen inventory, sorted for display. */
    fun kits(): Flow<List<Kit>> =
        combine(allKits(), inventories.chosen) { kits, owner -> kits.filter { it.owner == owner } }

    override fun allKits(): Flow<List<Kit>> = dao.all().map { kits -> kits.map { it.toKit() } }

    suspend fun add(kit: Kit) =
        transactions.write {
            dao.save(kit.toEntity(serverUpdatedAt = null))
            outbox.create(Kit.ENTITY, Kit.serializer(), kit)
        }

    /** Changes a kit and sends the changed fields. Returns false if the kit does not exist any more. */
    suspend fun update(
        id: String,
        change: (Kit) -> Kit,
    ): Boolean =
        transactions.write {
            val entity = dao.find(id) ?: return@write false
            val before = entity.toKit()
            val after = change(before)
            dao.save(after.toEntity(entity.serverUpdatedAt))
            outbox.update(Kit.ENTITY, Kit.serializer(), before, after, entity.serverUpdatedAt)
            true
        }

    /** The items of the kit stay. */
    suspend fun delete(id: String) =
        transactions.write {
            val entity = dao.find(id) ?: return@write
            dao.remove(id)
            outbox.delete(Kit.ENTITY, id, entity.serverUpdatedAt)
        }
}

class KitSyncHandler(
    private val dao: KitDao,
) : SyncHandler<Kit>(Kit.ENTITY, Kit.serializer()) {
    override suspend fun save(record: Kit) = dao.save(record.toEntity(serverUpdatedAt = record.updatedAt))

    override suspend fun localIds(owner: OwnerRef): List<String> = dao.ids(owner.type, owner.id)

    override suspend fun remove(id: String) = dao.remove(id)

    override suspend fun confirm(
        id: String,
        updatedAt: Instant,
    ) = dao.confirm(id, updatedAt)
}
