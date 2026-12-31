package com.floribe2000.climbinggear.client.core.sync

import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

/** How one kind of record gets from the server into the local database. Every slice contributes its own handlers. */
abstract class SyncHandler<T : SyncRecord>(
    val entity: SyncEntity,
    private val serializer: KSerializer<T>,
) {
    /** Inserts or replaces the local copy. */
    protected abstract suspend fun save(record: T)

    /** The ids of the local copies that come from the stream of [owner]. The user's stream also has the shared ones. */
    abstract suspend fun localIds(owner: OwnerRef): List<String>

    /** Removes the local copy, if there is one. */
    abstract suspend fun remove(id: String)

    /**
     * Remembers that the server has stored a change of this record at [updatedAt].
     *
     * Otherwise the next change would seem to be based on an outdated version. Does nothing for records that the app
     * never changes.
     */
    open suspend fun confirm(
        id: String,
        updatedAt: Instant,
    ) = Unit

    /** @throws IllegalArgumentException if this app version cannot read the record */
    suspend fun save(record: JsonObject) = save(GearJson.decodeFromJsonElement(serializer, record))
}
