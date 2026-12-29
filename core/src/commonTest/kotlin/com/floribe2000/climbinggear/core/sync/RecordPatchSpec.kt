package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.GearJson
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.time.Instant

@Serializable
private data class Note(
    override val id: String = "n1",
    val title: String = "Rope",
    val text: String? = null,
    val views: Int = 0,
    override val updatedAt: Instant = Instant.parse("2026-12-29T10:00:00Z"),
    override val deletedAt: Instant? = null,
) : SyncRecord

class RecordPatchSpec :
    FunSpec({
        val entity = SyncEntity("note", serverManagedFields = setOf("views"))

        fun changed(
            before: Note,
            after: Note,
        ) = RecordPatch.changedFields(entity, Note.serializer(), before, after)

        test("only changed fields are part of an update") {
            changed(Note(), Note(title = "Sling")) shouldBe JsonObject(mapOf("title" to JsonPrimitive("Sling")))
            changed(Note(), Note()) shouldBe JsonObject(emptyMap())
        }

        test("a cleared field is sent as null") {
            changed(Note(text = "old"), Note(text = null)) shouldBe JsonObject(mapOf("text" to JsonNull))
        }

        test("fields managed by the server are not sent") {
            val later = Instant.parse("2026-12-30T10:00:00Z")

            changed(Note(), Note(views = 5, updatedAt = later, deletedAt = later)) shouldBe JsonObject(emptyMap())
        }

        test("different records cannot be compared") {
            shouldThrow<IllegalArgumentException> { changed(Note(id = "n1"), Note(id = "n2")) }
        }

        test("applying the changed fields leads to the edited record") {
            val before = Note(text = "old")
            val after = before.copy(title = "Sling", text = null)
            val stored = GearJson.encodeToJsonElement(Note.serializer(), before).jsonObject

            val result = RecordPatch.apply(entity, stored, changed(before, after))

            GearJson.decodeFromJsonElement(Note.serializer(), result) shouldBe after
        }

        test("applying changes keeps fields this version does not know") {
            val stored = JsonObject(mapOf("title" to JsonPrimitive("Rope"), "color" to JsonPrimitive("red")))

            RecordPatch.apply(entity, stored, JsonObject(mapOf("title" to JsonPrimitive("Sling")))) shouldBe
                JsonObject(mapOf("title" to JsonPrimitive("Sling"), "color" to JsonPrimitive("red")))
        }

        test("applying changes never touches read-only fields") {
            val stored = GearJson.encodeToJsonElement(Note.serializer(), Note()).jsonObject
            val forged = JsonObject(mapOf("id" to JsonPrimitive("n2"), "views" to JsonPrimitive(99)))

            RecordPatch.apply(entity, stored, forged) shouldBe stored
        }
    })
