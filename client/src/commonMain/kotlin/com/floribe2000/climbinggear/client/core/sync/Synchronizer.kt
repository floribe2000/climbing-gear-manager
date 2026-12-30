package com.floribe2000.climbinggear.client.core.sync

import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.core.database.DeadLetterEntity
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationResult
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncApi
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
    user: OwnerRef,
    joinedClubs: JoinedClubs,
    appVersion: String,
    private val clock: Clock = Clock.System,
) {
    private val records = LocalRecords(dao, handlers)
    private val puller = Puller(api, dao, transactions, records, user, joinedClubs, appVersion, clock)

    /**
     * @param notify called with everything the user should be told about, also if the synchronisation fails later
     * @throws ApiException if the server could not be reached or did not answer properly. Everything confirmed up to
     * then is kept, the rest is repeated the next time.
     */
    suspend fun sync(notify: suspend (SyncNotice) -> Unit) {
        push(notify)
        puller.pull()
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
                    records.confirm(mutation.entity, mutation.recordId, it)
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
        if (current != null) records.apply(current) else records.remove(mutation.entity, mutation.recordId)
        // The change may have had effects on other records, for example a check on its item. A full pull undoes that.
        dao.resetCursor(SyncApi.INITIAL_CURSOR)
        dao.resetClubCursors(SyncApi.INITIAL_CURSOR)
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
