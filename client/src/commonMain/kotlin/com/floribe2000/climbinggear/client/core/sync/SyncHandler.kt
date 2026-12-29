package com.floribe2000.climbinggear.client.core.sync

import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject

/** How one kind of record gets from the server into the local database. Every slice contributes its own handlers. */
abstract class SyncHandler<T : SyncRecord>(
    val entity: SyncEntity,
    private val serializer: KSerializer<T>,
) {
    /** Inserts or replaces the local copy. */
    protected abstract suspend fun save(record: T)

    /** The ids of all local copies. */
    abstract suspend fun localIds(): List<String>

    /** Removes the local copy, if there is one. */
    abstract suspend fun remove(id: String)

    /** @throws IllegalArgumentException if this app version cannot read the record */
    suspend fun save(record: JsonObject) = save(GearJson.decodeFromJsonElement(serializer, record))
}
