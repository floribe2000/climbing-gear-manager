package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionQueries
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.GearConfigApi
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.MaterialList
import com.floribe2000.climbinggear.contract.gearconfig.QuestionList
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GearConfigRepository(
    private val materialDao: MaterialDao,
    private val questionDao: QuestionDao,
    private val api: ApiClient,
    private val transactions: LocalTransactions,
) : MaterialQueries,
    QuestionQueries {
    override fun materials(): Flow<List<Material>> = materialDao.all().map { all -> all.map { it.toMaterial() } }

    override fun questions(): Flow<List<ChecklistQuestion>> =
        questionDao.all().map { all -> all.map { it.toQuestion() } }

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
        transactions.write { saved.forEach { materialDao.save(it.toEntity()) } }
    }

    /** The same as [saveMaterials] for questions. */
    suspend fun saveQuestions(questions: List<ChecklistQuestion>) {
        val saved =
            api
                .put(
                    path = GearConfigApi.ADMIN_QUESTIONS_PATH,
                    body = QuestionList(questions),
                    content = QuestionList.serializer(),
                    answer = QuestionList.serializer(),
                ).questions
        transactions.write { saved.forEach { questionDao.save(it.toEntity()) } }
    }
}

class MaterialSyncHandler(
    private val dao: MaterialDao,
) : SyncHandler<Material>(Material.ENTITY, Material.serializer()) {
    override suspend fun save(record: Material) = dao.save(record.toEntity())

    override suspend fun localIds(owner: OwnerRef): List<String> = if (owner.clubId == null) dao.ids() else emptyList()

    override suspend fun remove(id: String) = dao.remove(id)
}

class QuestionSyncHandler(
    private val dao: QuestionDao,
) : SyncHandler<ChecklistQuestion>(ChecklistQuestion.ENTITY, ChecklistQuestion.serializer()) {
    override suspend fun save(record: ChecklistQuestion) = dao.save(record.toEntity())

    override suspend fun localIds(owner: OwnerRef): List<String> = if (owner.clubId == null) dao.ids() else emptyList()

    override suspend fun remove(id: String) = dao.remove(id)
}
