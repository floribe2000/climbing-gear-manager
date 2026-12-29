package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlin.time.Instant

/** What every synchronised record has in common. */
interface SyncRecord {
    val id: String

    /** Set by the server on every write. Clients never compare it with their own clock. */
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
 * @property name the value of `entity` in mutations and changes
 * @property serverManagedFields JSON fields that only the server sets, in addition to [ENVELOPE_FIELDS].
 * Clients do not send them in updates, and the server ignores them in every mutation.
 */
data class SyncEntity(
    val name: String,
    val serverManagedFields: Set<String> = emptySet(),
) {
    /** All fields that an update cannot change. */
    val readOnlyFields: Set<String> get() = ENVELOPE_FIELDS + IMMUTABLE_FIELDS + serverManagedFields

    companion object {
        val ENVELOPE_FIELDS = setOf("updatedAt", "deletedAt")
        val IMMUTABLE_FIELDS = setOf("id", "createdAt")
    }
}
