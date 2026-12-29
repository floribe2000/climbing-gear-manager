package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.core.sync.Change
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationResult
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.PullResponse
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.core.sync.SyncRecord
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.core.logging.logger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import kotlin.time.Clock
import kotlin.time.Instant

/** Push and pull for all [handlers]. Knows no kind of record by name. */
class SyncService(
    private val database: GearDatabase,
    private val handlers: List<SyncHandler<*>>,
    private val clock: () -> Instant = Clock.System::now,
) {
    private val handlersByEntity = handlers.associateBy { it.entity.name }

    /** The database lets only one push run at a time. Waiting here keeps its connections free for everybody else. */
    private val onePushAtATime = Mutex()

    /** Applies all [mutations] in one transaction. */
    suspend fun push(
        principal: Principal,
        mutations: List<Mutation>,
    ): List<MutationResult> {
        if (mutations.isEmpty()) return emptyList()
        val results =
            onePushAtATime.withLock {
                database.write {
                    val processor = PushProcessor(handlersByEntity, SyncWrite(principal, this, clock), this)
                    mutations.map(processor::process)
                }
            }
        logPush(mutations, results)
        return results
    }

    suspend fun pull(
        principal: Principal,
        since: Long,
        limit: Int,
    ): PullResponse =
        database
            .readSnapshot {
                if (since > highestServerSeq()) {
                    // The database was restored from a backup and has forgotten what the client saw.
                    PullResponse(emptyList(), SyncApi.INITIAL_CURSOR, hasMore = false, resync = true)
                } else {
                    changesSince(since, principal.ownerRefs(), limit)
                }
            }.also { log.d { "Pull: ${it.changes.size} changes, more to come: ${it.hasMore}" } }

    private fun changesSince(
        since: Long,
        owners: Set<OwnerRef>,
        limit: Int,
    ): PullResponse {
        // One more than asked for shows whether there is more to come.
        val changes = handlers.flatMap { it.changesSince(since, owners, limit + 1) }.sortedBy { it.serverSeq }
        val page = changes.take(limit)
        return PullResponse(page, next = page.lastOrNull()?.serverSeq ?: since, hasMore = changes.size > limit)
    }

    private fun <T : SyncRecord> SyncHandler<T>.changesSince(
        since: Long,
        owners: Set<OwnerRef>,
        limit: Int,
    ): List<Change> = table.changesSince(since, owners, limit).map(::toChange)

    private fun JdbcTransaction.highestServerSeq(): Long =
        checkNotNull(
            exec("SELECT last_value FROM server_seq") { result ->
                result.next()
                result.getLong(1)
            },
        )

    /** Ids and counts only. The payload belongs to the user. */
    private fun logPush(
        mutations: List<Mutation>,
        results: List<MutationResult>,
    ) {
        mutations.zip(results).forEach { (mutation, result) ->
            // These are texts from the client, which can contain anything.
            val entity = mutation.entity.takeIf { it in handlersByEntity } ?: "of an unknown kind"
            val id = mutation.recordId.takeIf(Ids::isValid) ?: "without a valid id"
            val summary = { "${mutation.op} $entity $id: ${result.result} ${result.reason ?: ""}".trim() }
            val isNoteworthy =
                result.result == MutationStatus.REJECTED || result.result == MutationStatus.OVERWROTE_NEWER
            if (isNoteworthy) log.w(message = summary) else log.d(message = summary)
        }
        log.i { "Push: " + results.groupingBy { it.result }.eachCount() }
    }

    private companion object {
        val log = logger<SyncService>()
    }
}
