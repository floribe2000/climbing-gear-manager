package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.sync.Outbox
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.inspections.api.Sessions
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

class SessionRepository(
    private val dao: SessionDao,
    private val outbox: Outbox,
    private val transactions: LocalTransactions,
    private val clock: Clock = Clock.System,
) : Sessions {
    override fun sessions(): Flow<List<InspectionSession>> = dao.all().map { all -> all.map { it.toSession() } }

    /** Returns the id of the new session. */
    suspend fun start(
        owner: OwnerRef,
        title: String,
        notes: String,
        itemIds: List<String>,
    ): String {
        val now = clock.now()
        val session =
            InspectionSession(
                id = Ids.new(),
                owner = owner,
                title = title.trim(),
                startedAt = now,
                itemIds = itemIds,
                notes = notes.trim().ifEmpty { null },
                createdAt = now,
                updatedAt = now,
            )
        transactions.write {
            dao.save(session.toEntity(serverUpdatedAt = null))
            outbox.create(InspectionSession.ENTITY, InspectionSession.serializer(), session)
        }
        return session.id
    }

    suspend fun finish(id: String) = update(id) { it.copy(finishedAt = clock.now()) }

    /** Takes [finish] back. */
    suspend fun reopen(id: String) = update(id) { it.copy(finishedAt = null) }

    private suspend fun update(
        id: String,
        change: (InspectionSession) -> InspectionSession,
    ) = transactions.write {
        val entity = dao.find(id) ?: return@write
        val before = entity.toSession()
        val after = change(before)
        dao.save(after.toEntity(entity.serverUpdatedAt))
        outbox.update(
            InspectionSession.ENTITY,
            InspectionSession.serializer(),
            before,
            after,
            entity.serverUpdatedAt,
        )
    }

    /** The inspections stay in the history of their items. */
    suspend fun delete(id: String) =
        transactions.write {
            val entity = dao.find(id) ?: return@write
            dao.remove(id)
            outbox.delete(InspectionSession.ENTITY, id, entity.serverUpdatedAt)
        }
}

class SessionSyncHandler(
    private val dao: SessionDao,
) : SyncHandler<InspectionSession>(InspectionSession.ENTITY, InspectionSession.serializer()) {
    override suspend fun save(record: InspectionSession) = dao.save(record.toEntity(serverUpdatedAt = record.updatedAt))

    override suspend fun localIds(owner: OwnerRef): List<String> = dao.ids(owner.type, owner.id)

    override suspend fun remove(id: String) = dao.remove(id)

    override suspend fun confirm(
        id: String,
        updatedAt: Instant,
    ) = dao.confirm(id, updatedAt)
}
