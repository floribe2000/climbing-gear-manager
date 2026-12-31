package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.core.sync.SyncEntity
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * One push, or another change of synchronised records, that is being applied. The only source of `updatedAt` and
 * `serverSeq`.
 *
 * Writes are serialised by a lock that is held until the transaction ends. Otherwise a transaction could commit a lower
 * `serverSeq` after a client has already seen a higher one, and that client would never pull the record.
 */
class SyncWrite internal constructor(
    signedIn: Principal,
    private val transaction: JdbcTransaction,
    clock: () -> Instant,
    clubsOf: (userId: String) -> Set<String>,
) {
    /** Knows the clubs of this moment. Since the user signed in, the request may have waited for a long time. */
    val principal: Principal

    /**
     * The same for all changes of this push, and later than in every push before, even if the clock was set back.
     * Milliseconds, because clients may not store more.
     */
    internal val now: Instant

    /** The date in UTC. Where the user is, it can already be tomorrow, which the rules of the contracts allow for. */
    val today: LocalDate get() = now.toLocalDateTime(TimeZone.UTC).date

    /** When the records changed by this push were last changed by somebody else; null if never. */
    private val lastForeignChange = mutableMapOf<RecordKey, Instant?>()
    private val earlierPushes = mutableSetOf<Instant>()

    init {
        transaction.exec("SELECT pg_advisory_xact_lock($WRITE_LOCK)")
        principal = signedIn.copy(clubIds = clubsOf(signedIn.userId))
        val time = Instant.fromEpochMilliseconds(clock().toEpochMilliseconds())
        now = maxOf(time, MutationsTable.lastPush()?.plus(1.milliseconds) ?: time)
    }

    /**
     * To be called once for every changed record, right before it is written.
     *
     * @param previousUpdatedAt `updatedAt` of the record as it is stored now, or null for a new one
     */
    fun stamp(
        entity: SyncEntity,
        recordId: String,
        previousUpdatedAt: Instant?,
    ): Stamp {
        lastForeignChange(entity, recordId, previousUpdatedAt)
        return Stamp(now, nextServerSeq())
    }

    /** Several edits made offline to the same record must not count as conflicts with each other. */
    internal fun lastForeignChange(
        entity: SyncEntity,
        recordId: String,
        storedUpdatedAt: Instant?,
    ): Instant? {
        val key = RecordKey(entity.name, recordId)
        if (key !in lastForeignChange) lastForeignChange[key] = storedUpdatedAt?.takeIf { it !in earlierPushes }
        return lastForeignChange[key]
    }

    /** The client repeats a mutation from an earlier push, so what changed at [appliedAt] was its own work. */
    internal fun recogniseEarlierPush(appliedAt: Instant) {
        earlierPushes += appliedAt
    }

    private fun nextServerSeq(): Long =
        checkNotNull(
            transaction.exec("SELECT nextval('server_seq')") { result ->
                result.next()
                result.getLong(1)
            },
        )

    data class Stamp(
        val updatedAt: Instant,
        val serverSeq: Long,
    )

    private data class RecordKey(
        val entity: String,
        val id: String,
    )

    private companion object {
        /** Any number, as long as nothing else in this database uses the same one. */
        const val WRITE_LOCK = 4_327_001L
    }
}
