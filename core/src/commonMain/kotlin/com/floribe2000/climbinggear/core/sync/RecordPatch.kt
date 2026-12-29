package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.GearJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Creates and applies the payload of an update.
 *
 * An update carries only the fields the user changed. That way a device with old data cannot revert fields it did not
 * touch, and an older app cannot wipe fields it does not know. A field is always sent as a whole: a changed kit
 * contains the complete list of its items, a changed item all of its attributes.
 */
object RecordPatch {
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
}
