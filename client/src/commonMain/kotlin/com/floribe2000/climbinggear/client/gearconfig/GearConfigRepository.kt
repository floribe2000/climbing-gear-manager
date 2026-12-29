package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.contract.gearconfig.Material
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GearConfigRepository(
    private val dao: MaterialDao,
) : MaterialQueries {
    override fun materials(): Flow<List<Material>> = dao.all().map { all -> all.map { it.toMaterial() } }
}

class MaterialSyncHandler(
    private val dao: MaterialDao,
) : SyncHandler<Material>(Material.ENTITY, Material.serializer()) {
    override suspend fun save(record: Material) = dao.save(record.toEntity())

    override suspend fun localIds(): List<String> = dao.ids()

    override suspend fun remove(id: String) = dao.remove(id)
}
