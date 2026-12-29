package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.GearJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.time.Instant

/**
 * Creates and applies the payloads of mutations.
 *
 * An update carries only the fields the user changed. That way a device with old data cannot revert fields it did not
 * touch, and an older app cannot wipe fields it does not know. A field is always sent as a whole: a changed kit
 * contains the complete list of its items, a changed item all of its attributes. For the same reason, a new field
 * inside a nested object such as an inspection answer is not protected from older apps.
 */
object RecordPatch {
    /** The payload of a create: the whole record without the fields that the server sets. */
    fun <T : SyncRecord> createPayload(
        entity: SyncEntity,
        serializer: KSerializer<T>,
        record: T,
    ): JsonObject = withoutServerManagedFields(entity, GearJson.encodeToJsonElement(serializer, record).jsonObject)

    /** Makes a record from the payload of a create. Values for server-managed fields are ignored, also forged ones. */
    fun create(
        entity: SyncEntity,
        payload: JsonObject,
        updatedAt: Instant,
    ): JsonObject =
        JsonObject(withoutServerManagedFields(entity, payload) + ("updatedAt" to JsonPrimitive(updatedAt.toString())))

    /** The payload of an update. Empty if nothing has changed; then there is nothing to send. */
    fun <T : SyncRecord> changedFields(
        entity: SyncEntity,
        serializer: KSerializer<T>,
        before: T,
        after: T,
    ): JsonObject {
        require(before.id == after.id) { "Cannot compare two different records" }
        val old = GearJson.encodeToJsonElement(serializer, before).jsonObject
        val new = GearJson.encodeToJsonElement(serializer, after).jsonObject
        return JsonObject(new.filter { (field, value) -> field !in entity.readOnlyFields && old[field] != value })
    }

    /** Returns [record] with the fields of [changes] replaced. Fields that an update may not change are ignored. */
    fun apply(
        entity: SyncEntity,
        record: JsonObject,
        changes: JsonObject,
    ): JsonObject = JsonObject(record + changes.filterKeys { it !in entity.readOnlyFields })

    private fun withoutServerManagedFields(
        entity: SyncEntity,
        record: JsonObject,
    ) = JsonObject(record.filterKeys { it !in entity.serverManagedFields })
}
