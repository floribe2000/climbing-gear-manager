package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.sync.Change
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import com.floribe2000.climbinggear.core.sync.Tombstone
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** What a slice contributes to the synchronisation: one kind of record that clients can pull. */
open class SyncHandler<T : SyncRecord>(
    val entity: SyncEntity,
    private val serializer: KSerializer<T>,
    open val table: SyncTable<T>,
) {
    fun toChange(stored: StoredRecord<T>): Change {
        val deletedAt = stored.record.deletedAt
        return if (deletedAt == null) {
            Change(entity.name, stored.serverSeq, record = encode(stored.record))
        } else {
            Change(entity.name, stored.serverSeq, tombstone = Tombstone(stored.record.id, deletedAt))
        }
    }

    internal fun encode(record: T): JsonObject = GearJson.encodeToJsonElement(serializer, record).jsonObject

    /** @throws IllegalArgumentException if [json] is not a valid record */
    internal fun decode(json: JsonObject): T = GearJson.decodeFromJsonElement(serializer, json)
}

/** A kind of record that belongs to a user or a club and that they can also change. */
abstract class OwnedSyncHandler<T : OwnedRecord>(
    entity: SyncEntity,
    serializer: KSerializer<T>,
    override val table: OwnedSyncTable<T>,
) : SyncHandler<T>(entity, serializer, table) {
    /** What clients may do with these records. */
    open val allowedOps: Set<MutationOp> = MutationOp.entries.toSet()

    /**
     * Whether [record] follows the rules of its slice. Id, owner, length and texts have been checked already.
     *
     * @param previous the record before the change, or null for a new one
     */
    abstract fun isValid(
        write: SyncWrite,
        record: T,
        previous: T?,
    ): Boolean

    /** Updates what follows from the record. Also called after a delete, when `record.deletedAt` is set. */
    open fun afterWrite(
        write: SyncWrite,
        record: T,
        previous: T?,
    ) = Unit
}
