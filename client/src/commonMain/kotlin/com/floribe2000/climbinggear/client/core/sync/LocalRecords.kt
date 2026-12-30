package com.floribe2000.climbinggear.client.core.sync

import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.Change
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.RecordPatch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Instant

private val log = Logger.withTag("sync")

/**
 * The local copies of all kinds of records.
 *
 * Changes of the user that are still in the outbox always survive. Call the functions in a transaction.
 */
internal class LocalRecords(
    private val dao: SyncDao,
    handlers: List<SyncHandler<*>>,
) {
    private val handlers = handlers.associateBy { it.entity.name }

    /** Stores the server's version of a record. Changes that are still in the outbox stay on top of it. */
    suspend fun apply(change: Change) {
        val handler = handlers[change.entity]
        val record = change.record
        val id = change.recordId
        change.tombstone?.let { handler?.remove(it.id) }
        if (handler != null && record != null && id != null) save(handler, id, record)
    }

    private suspend fun save(
        handler: SyncHandler<*>,
        id: String,
        record: JsonObject,
    ) {
        val pending = dao.pendingMutations(handler.entity.name, id)
        if (pending.any { it.op == MutationOp.DELETE }) return
        val merged =
            pending
                .filter { it.op == MutationOp.UPDATE }
                .fold(record) { merged, mutation -> RecordPatch.apply(handler.entity, merged, mutation.payload) }
        try {
            handler.save(merged)
        } catch (unreadable: IllegalArgumentException) {
            // One bad record must not keep all others from arriving. The message could quote the record.
            log.e { "Skipped unreadable ${handler.entity.name} $id: ${unreadable::class.simpleName}" }
        }
    }

    /** See [SyncHandler.confirm]. */
    suspend fun confirm(
        entity: String,
        id: String,
        updatedAt: Instant,
    ) {
        handlers[entity]?.confirm(id, updatedAt)
    }

    suspend fun remove(
        entity: String,
        id: String,
    ) {
        handlers[entity]?.remove(id)
    }

    /**
     * Removes what this device has from the stream of [owner].
     *
     * @param except pairs of entity and record id that stay, besides those with changes in the outbox
     */
    suspend fun removeAllOf(
        owner: OwnerRef,
        except: Set<Pair<String, String>> = emptySet(),
    ) = handlers.forEach { (entity, handler) ->
        handler
            .localIds(owner)
            .filter { (entity to it) !in except && dao.pendingMutations(entity, it).isEmpty() }
            .forEach { handler.remove(it) }
    }
}

internal val Change.recordId: String?
    get() = (record?.get("id") as? JsonPrimitive)?.content
