package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlin.time.Instant

/** What every synchronised record has in common. */
interface SyncRecord {
    val id: String

    /**
     * Set by the server on every write, in whole microseconds, because PostgreSQL stores no more than that. Clients
     * never compare it with their own clock. A record the server has not seen yet has its `createdAt` here.
     */
    val updatedAt: Instant

    /** Set by the server when the record is deleted. Deleted records are kept as tombstones. */
    val deletedAt: Instant?
}

/** A record that belongs to a user (or later a group), as opposed to the global configuration. */
interface OwnedRecord : SyncRecord {
    val owner: OwnerRef

    /** Set by the client that created the record, so it is also right for records created offline. */
    val createdAt: Instant
}

/**
 * Describes one kind of synchronised record.
 *
 * @param serverManaged JSON fields that only the server sets, besides `updatedAt` and `deletedAt`
 * @param immutable JSON fields that are fixed once the record exists, besides `id`, `owner` and `createdAt`
 * @property name the value of `entity` in mutations and changes
 */
class SyncEntity(
    val name: String,
    serverManaged: Set<String> = emptySet(),
    immutable: Set<String> = emptySet(),
) {
    /** Clients do not send these fields, and the server ignores them in every mutation. */
    val serverManagedFields: Set<String> = setOf("updatedAt", "deletedAt") + serverManaged

    /**
     * Fields an update cannot change. The owner is one of them, because otherwise an update could move a record into
     * the inventory of somebody else.
     */
    val readOnlyFields: Set<String> = serverManagedFields + setOf("id", "owner", "createdAt") + immutable
}
