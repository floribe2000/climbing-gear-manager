package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.contract.gearconfig.GearConfigApi
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.MaterialList
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GearConfigRepository(
    private val dao: MaterialDao,
    private val api: ApiClient,
    private val transactions: LocalTransactions,
) : MaterialQueries {
    override fun materials(): Flow<List<Material>> = dao.all().map { all -> all.map { it.toMaterial() } }

    /**
     * Saves all [materials] for everybody, or none. Only admins may do that, and it needs a connection.
     *
     * @throws com.floribe2000.climbinggear.client.core.net.ApiException if the server did not save them
     */
    suspend fun saveMaterials(materials: List<Material>) {
        val saved =
            api
                .put(
                    path = GearConfigApi.ADMIN_MATERIALS_PATH,
                    body = MaterialList(materials),
                    content = MaterialList.serializer(),
                    answer = MaterialList.serializer(),
                ).materials
        // The synchronisation would bring them too, but the user should see them at once.
        transactions.write { saved.forEach { dao.save(it.toEntity()) } }
    }
}

class MaterialSyncHandler(
    private val dao: MaterialDao,
) : SyncHandler<Material>(Material.ENTITY, Material.serializer()) {
    override suspend fun save(record: Material) = dao.save(record.toEntity())

    override suspend fun localIds(owner: OwnerRef): List<String> = if (owner.clubId == null) dao.ids() else emptyList()

    override suspend fun remove(id: String) = dao.remove(id)
}
