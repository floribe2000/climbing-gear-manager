package com.floribe2000.climbinggear.client.core.sync

import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.RecordPatch
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Collects the user's changes for the server.
 *
 * Call it in the same transaction that changes the local record, see `LocalTransactions`.
 */
class Outbox(
    private val dao: SyncDao,
    private val clock: Clock = Clock.System,
) {
    suspend fun <T : SyncRecord> create(
        entity: SyncEntity,
        serializer: KSerializer<T>,
        record: T,
    ) = enqueue(
        entity = entity,
        op = MutationOp.CREATE,
        recordId = record.id,
        payload = RecordPatch.createPayload(entity, serializer, record),
        serverUpdatedAt = null,
    )

    /**
     * Does nothing if no field was changed.
     *
     * @param serverUpdatedAt when the server last changed the record as far as this device knows, or null if the
     * record has never come from the server
     */
    suspend fun <T : SyncRecord> update(
        entity: SyncEntity,
        serializer: KSerializer<T>,
        before: T,
        after: T,
        serverUpdatedAt: Instant?,
    ) {
        val changes = RecordPatch.changedFields(entity, serializer, before, after)
        if (changes.isNotEmpty()) enqueue(entity, MutationOp.UPDATE, after.id, changes, serverUpdatedAt)
    }

    /** @param serverUpdatedAt see [update] */
    suspend fun delete(
        entity: SyncEntity,
        recordId: String,
        serverUpdatedAt: Instant?,
    ) = enqueue(entity, MutationOp.DELETE, recordId, JsonObject(emptyMap()), serverUpdatedAt)

    private suspend fun enqueue(
        entity: SyncEntity,
        op: MutationOp,
        recordId: String,
        payload: JsonObject,
        serverUpdatedAt: Instant?,
    ) = dao.enqueue(
        OutboxEntity(
            mutationId = Ids.new(),
            entity = entity.name,
            op = op,
            recordId = recordId,
            payloadJson = GearJson.encodeToString(payload),
            baseUpdatedAt = serverUpdatedAt,
            createdAt = clock.now(),
        ),
    )
}

internal val OutboxEntity.payload: JsonObject get() = GearJson.decodeFromString(payloadJson)

internal fun OutboxEntity.toMutation() =
    Mutation(
        mutationId = mutationId,
        entity = entity,
        op = op,
        recordId = recordId,
        payload = payload,
        baseUpdatedAt = baseUpdatedAt,
    )
