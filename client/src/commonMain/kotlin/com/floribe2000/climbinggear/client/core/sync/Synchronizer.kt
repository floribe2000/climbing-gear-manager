package com.floribe2000.climbinggear.client.core.sync

import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.core.database.DeadLetterEntity
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.database.SyncStateEntity
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.core.sync.Change
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationResult
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.PullResponse
import com.floribe2000.climbinggear.core.sync.RecordPatch
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncApi
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Clock

private val log = Logger.withTag("sync")

/**
 * Exchanges changes with the server: first sends the outbox, then reads what is new.
 *
 * Must not run twice at the same time; [SyncEngine] takes care of that.
 */
class Synchronizer(
    private val api: SyncApiClient,
    private val dao: SyncDao,
    private val transactions: LocalTransactions,
    handlers: List<SyncHandler<*>>,
    private val appVersion: String,
    private val clock: Clock = Clock.System,
) {
    private val handlers = handlers.associateBy { it.entity.name }

    /**
     * @param notify called with everything the user should be told about, also if the synchronisation fails later
     * @throws ApiException if the server could not be reached or did not answer properly. Everything confirmed up to
     * then is kept, the rest is repeated the next time.
     */
    suspend fun sync(notify: suspend (SyncNotice) -> Unit) {
        push(notify)
        pull()
    }

    private suspend fun push(notify: suspend (SyncNotice) -> Unit) {
        // Not simply "until the outbox is empty", because mutations that an older server does not know stay in it.
        var position = 0L
        while (true) {
            val batch = dao.mutationsAfter(position, SyncApi.PUSH_LIMIT)
            if (batch.isEmpty()) return
            val results = api.push(batch.map { it.toMutation() }).associateBy { it.mutationId }
            if (batch.any { it.mutationId !in results }) throw ApiException.Failed(HTTP_OK, "missing results")
            transactions.write {
                batch.forEach { mutation -> settle(mutation, results.getValue(mutation.mutationId)) }
            }
            results.values.mapNotNullTo(mutableSetOf()) { it.notice }.forEach { notify(it) }
            position = batch.last().position
        }
    }

    private suspend fun settle(
        mutation: OutboxEntity,
        result: MutationResult,
    ) {
        when {
            result.result.isApplied -> {
                dao.remove(mutation.mutationId)
                result.updatedAt?.let {
                    dao.rebase(mutation.entity, mutation.recordId, it)
                    handlers[mutation.entity]?.confirm(mutation.recordId, it)
                }
                if (result.result == MutationStatus.OVERWROTE_NEWER) {
                    log.i { "A change of ${mutation.entity} ${mutation.recordId} replaced a newer one" }
                }
            }

            result.reason != RejectionReason.UNKNOWN_ENTITY -> {
                reject(mutation, result)
            }
        }
    }

    private suspend fun reject(
        mutation: OutboxEntity,
        result: MutationResult,
    ) {
        val pending = dao.pendingMutations(mutation.entity, mutation.recordId)
        // Already refused together with the create of the same record.
        if (pending.none { it.mutationId == mutation.mutationId }) return
        log.w { "The server rejected ${mutation.op} of ${mutation.entity} ${mutation.recordId}: ${result.reason}" }
        val refused = if (mutation.op == MutationOp.CREATE) pending else listOf(mutation)
        refused.forEach {
            dao.remove(it.mutationId)
            dao.addDeadLetter(it.rejected(result.reason ?: RejectionReason.UNKNOWN))
        }
        val current = result.current
        if (current != null) apply(current) else handlers[mutation.entity]?.remove(mutation.recordId)
        // The change may have had effects on other records, for example a check on its item. A full pull undoes that.
        dao.resetCursor(SyncApi.INITIAL_CURSOR)
    }

    private suspend fun pull() {
        // Another app version may have skipped or simplified something that this one understands.
        val state = dao.state()?.takeIf { it.appVersion == appVersion }
        val cursor = state?.cursor ?: SyncApi.INITIAL_CURSOR
        if (cursor == SyncApi.INITIAL_CURSOR || !pullChanges(cursor)) pullEverything()
    }

    /** @return false if the server wants the client to pull everything instead */
    private suspend fun pullChanges(since: Long): Boolean {
        var cursor = since
        while (true) {
            val answer = pullPage(cursor)
            if (answer.resync) return false
            transactions.write {
                answer.changes.forEach { apply(it) }
                val syncedAt = if (answer.hasMore) dao.state()?.syncedAt else clock.now()
                dao.saveState(SyncStateEntity(cursor = answer.next, appVersion = appVersion, syncedAt = syncedAt))
            }
            cursor = answer.next
            if (!answer.hasMore) return true
        }
    }

    /**
     * Reads all records and removes local ones that the server does not have.
     *
     * The cursor is only stored at the end. If this is interrupted, it starts from the beginning the next time.
     */
    private suspend fun pullEverything() {
        val received = mutableSetOf<Pair<String, String>>()
        var cursor = SyncApi.INITIAL_CURSOR
        do {
            val answer = pullPage(cursor)
            transactions.write { answer.changes.forEach { apply(it) } }
            answer.changes.mapNotNullTo(received) { change -> change.record?.recordId?.let { change.entity to it } }
            cursor = answer.next
        } while (answer.hasMore)
        transactions.write {
            handlers.forEach { (entity, handler) ->
                handler
                    .localIds()
                    .filter { (entity to it) !in received && dao.pendingMutations(entity, it).isEmpty() }
                    .forEach { handler.remove(it) }
            }
            dao.saveState(SyncStateEntity(cursor = cursor, appVersion = appVersion, syncedAt = clock.now()))
        }
    }

    private suspend fun pullPage(cursor: Long): PullResponse {
        val answer = api.pull(cursor)
        if (answer.hasMore && answer.next <= cursor) throw ApiException.Failed(HTTP_OK, "cursor does not advance")
        log.d { "Pulled ${answer.changes.size} changes" }
        return answer
    }

    /** Stores the server's version of a record. Changes of the user that are still in the outbox stay on top of it. */
    private suspend fun apply(change: Change) {
        val handler = handlers[change.entity]
        val record = change.record
        val id = record?.recordId
        change.tombstone?.let { handler?.remove(it.id) }
        if (handler != null && id != null) save(handler, id, record)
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

    private fun OutboxEntity.rejected(reason: RejectionReason) =
        DeadLetterEntity(
            mutationId = mutationId,
            entity = entity,
            op = op,
            recordId = recordId,
            payloadJson = payloadJson,
            reason = reason,
            rejectedAt = clock.now(),
        )

    private val MutationResult.notice: SyncNotice?
        get() =
            when (result) {
                MutationStatus.OVERWROTE_NEWER -> {
                    SyncNotice.OVERWROTE_NEWER
                }

                MutationStatus.REJECTED -> {
                    SyncNotice.CHANGE_REJECTED.takeIf { reason != RejectionReason.UNKNOWN_ENTITY }
                }

                MutationStatus.APPLIED, MutationStatus.ALREADY_APPLIED -> {
                    null
                }
            }

    private companion object {
        const val HTTP_OK = 200
    }
}

private val JsonObject.recordId: String?
    get() = (get("id") as? JsonPrimitive)?.content
