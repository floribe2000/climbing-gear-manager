package com.floribe2000.climbinggear.client.core.sync

import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.core.database.ClubSyncStateEntity
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.database.SyncStateEntity
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.PullResponse
import com.floribe2000.climbinggear.core.sync.SyncApi
import kotlin.time.Clock

private val log = Logger.withTag("sync")

/**
 * Reads what is new on the server: the user's own stream, then the stream of every club of the user.
 *
 * Every stream has its own cursor, because a user can join a club whose records are older than the last pull.
 */
internal class Puller(
    private val api: SyncApiClient,
    private val dao: SyncDao,
    private val transactions: LocalTransactions,
    private val records: LocalRecords,
    private val user: OwnerRef,
    private val joinedClubs: JoinedClubs,
    private val appVersion: String,
    private val clock: Clock,
) {
    /** @throws ApiException also if only one club could not be pulled, but not before all others have been */
    suspend fun pull() {
        pull(user)
        var failure: ApiException.Failed? = null
        removeLeftClubs().forEach { clubId -> pullClub(clubId)?.let { failure = failure ?: it } }
        failure?.let { throw it }
        dao.markSynced(clock.now())
    }

    /**
     * The user's own stream contains the memberships, so pull it before.
     *
     * @return ids of the clubs that the user still belongs to
     */
    private suspend fun removeLeftClubs(): Set<String> {
        val joined = joinedClubs.clubIds()
        dao.syncedClubIds().filter { it !in joined }.forEach { removeClub(it) }
        return joined
    }

    /** There are no tombstones for this, because the club still has its records. */
    private suspend fun removeClub(clubId: String) =
        transactions.write {
            log.i { "Removing the records of the club $clubId" }
            records.removeAllOf(OwnerRef.club(clubId))
            dao.removeClubState(clubId)
        }

    /** @return what went wrong, or null. One club must not keep the others from arriving. */
    private suspend fun pullClub(clubId: String): ApiException.Failed? =
        try {
            pull(OwnerRef.club(clubId))
            null
        } catch (failure: ApiException.Failed) {
            log.w { "Cannot pull the club $clubId, status ${failure.status}" }
            failure.takeUnless { it.status == HTTP_FORBIDDEN && hasLeft(clubId) }
        }

    /** Asks the server, because the user may have left the club a moment ago. */
    private suspend fun hasLeft(clubId: String): Boolean {
        pull(user)
        return clubId !in removeLeftClubs()
    }

    private suspend fun pull(owner: OwnerRef) {
        val cursor = cursor(owner)
        if (cursor == SyncApi.INITIAL_CURSOR || !pullChanges(owner, cursor)) pullEverything(owner)
    }

    /** @return false if the server wants the client to pull everything instead */
    private suspend fun pullChanges(
        owner: OwnerRef,
        since: Long,
    ): Boolean {
        var cursor = since
        while (true) {
            val answer = pullPage(owner, cursor)
            if (answer.resync) return false
            transactions.write {
                answer.changes.forEach { records.apply(it) }
                saveCursor(owner, answer.next)
            }
            cursor = answer.next
            if (!answer.hasMore) return true
        }
    }

    /**
     * Reads all records of [owner] and removes local ones that the server does not have.
     *
     * The cursor is only stored at the end. If this is interrupted, it starts from the beginning the next time.
     */
    private suspend fun pullEverything(owner: OwnerRef) {
        // Before the first record arrives, so that the records of a club can be found again after leaving it.
        saveCursor(owner, SyncApi.INITIAL_CURSOR)
        val received = mutableSetOf<Pair<String, String>>()
        var cursor = SyncApi.INITIAL_CURSOR
        do {
            val answer = pullPage(owner, cursor)
            transactions.write { answer.changes.forEach { records.apply(it) } }
            answer.changes.mapNotNullTo(received) { change -> change.recordId?.let { change.entity to it } }
            cursor = answer.next
        } while (answer.hasMore)
        transactions.write {
            records.removeAllOf(owner, except = received)
            saveCursor(owner, cursor)
        }
    }

    private suspend fun pullPage(
        owner: OwnerRef,
        cursor: Long,
    ): PullResponse {
        val answer = api.pull(owner, cursor)
        if (answer.hasMore && answer.next <= cursor) throw ApiException.Failed(HTTP_OK, "cursor does not advance")
        log.d { "Pulled ${answer.changes.size} changes" }
        return answer
    }

    private suspend fun cursor(owner: OwnerRef): Long {
        val clubId = owner.clubId
        val (cursor, version) =
            if (clubId == null) {
                dao.state().let { it?.cursor to it?.appVersion }
            } else {
                dao.clubState(clubId).let { it?.cursor to it?.appVersion }
            }
        // Another app version may have skipped or simplified something that this one understands.
        return cursor?.takeIf { version == appVersion } ?: SyncApi.INITIAL_CURSOR
    }

    private suspend fun saveCursor(
        owner: OwnerRef,
        cursor: Long,
    ) {
        val clubId = owner.clubId
        if (clubId == null) {
            dao.saveState(SyncStateEntity(cursor = cursor, appVersion = appVersion, syncedAt = dao.state()?.syncedAt))
        } else {
            // Pulling everything again does not make a club incomplete.
            val isComplete = cursor != SyncApi.INITIAL_CURSOR || dao.clubState(clubId)?.isComplete == true
            dao.saveClubState(ClubSyncStateEntity(clubId, cursor, appVersion, isComplete))
        }
    }

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_FORBIDDEN = 403
    }
}
