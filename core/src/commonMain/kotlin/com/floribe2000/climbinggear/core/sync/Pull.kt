package com.floribe2000.climbinggear.core.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

/** Stands in for a deleted record. */
@Serializable
data class Tombstone(
    val id: String,
    val deletedAt: Instant,
)

/**
 * The current state of one record. Exactly one of [record] and [tombstone] is set. A deleted record is always sent as
 * a tombstone, never as a record with `deletedAt`.
 *
 * Clients skip an [entity] they do not know. After an app update they pull again from the start, because the older
 * version may have skipped or simplified something the new one understands.
 *
 * @property serverSeq grows with every write. It must not become visible before all lower ones are, otherwise a client
 * whose cursor is already past it never gets the record. The server therefore writes one transaction at a time.
 */
@Serializable
data class Change(
    val entity: String,
    val serverSeq: Long,
    val record: JsonObject? = null,
    val tombstone: Tombstone? = null,
) {
    init {
        require((record == null) != (tombstone == null)) { "A change has either a record or a tombstone" }
    }
}

/**
 * Answer to `GET /sync/pull?since=<cursor>&limit=<n>`: changes with a `serverSeq` above the cursor, in ascending order.
 * The user's own records with the global configuration and the records of every club are separate streams. Each has its
 * own cursor, see [SyncApi.clubPullPath].
 *
 * @property next the cursor for the next pull; the requested one if there are no changes
 * @property hasMore whether to pull again right away
 * @property resync the client has to pull everything again, for example after the server's database was restored.
 * [changes] is empty then.
 * The client starts over at [SyncApi.INITIAL_CURSOR] and afterwards removes local records of the
 * same stream that were not part of the complete pull, except those with mutations in the outbox. A pull from the
 * initial cursor never asks for a resync.
 */
@Serializable
data class PullResponse(
    val changes: List<Change>,
    val next: Long,
    val hasMore: Boolean,
    val resync: Boolean = false,
)
