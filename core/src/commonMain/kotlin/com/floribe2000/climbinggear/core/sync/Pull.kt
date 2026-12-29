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
 * The current state of one record. Exactly one of [record] and [tombstone] is set.
 *
 * Clients skip an [entity] they do not know. After an app update they pull again from the start, because the older
 * version may have skipped or simplified something the new one understands.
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
 *
 * @property next the cursor for the next pull; the requested one if there are no changes
 * @property hasMore whether to pull again right away
 * @property resync the client must drop its cursor and pull everything again, for example after joining a group
 */
@Serializable
data class PullResponse(
    val changes: List<Change>,
    val next: Long,
    val hasMore: Boolean,
    val resync: Boolean = false,
)
