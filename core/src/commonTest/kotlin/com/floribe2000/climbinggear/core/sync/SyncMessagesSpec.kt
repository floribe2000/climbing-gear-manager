package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.GearJson
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Instant

class SyncMessagesSpec :
    FunSpec({
        test("a push survives a round trip, including fields that were cleared") {
            val request =
                PushRequest(
                    listOf(
                        Mutation(
                            mutationId = "m1",
                            entity = "item",
                            op = MutationOp.UPDATE,
                            recordId = "i1",
                            payload = JsonObject(mapOf("notes" to JsonNull)),
                            baseUpdatedAt = Instant.parse("2026-12-29T10:00:00.123456Z"),
                        ),
                    ),
                )

            val json = GearJson.encodeToString(request)

            GearJson.decodeFromString<PushRequest>(json) shouldBe request
        }

        test("the format of a mutation is what the plan documents") {
            val json =
                """
                {"mutationId":"m1","entity":"item","op":"DELETE","recordId":"i1","unknown":true}
                """.trimIndent()

            GearJson.decodeFromString<Mutation>(json) shouldBe
                Mutation("m1", "item", MutationOp.DELETE, recordId = "i1")
        }

        test("a rejection carries the reason and the server's record") {
            val result =
                MutationResult(
                    mutationId = "m1",
                    result = MutationStatus.REJECTED,
                    reason = RejectionReason.INVALID_PAYLOAD,
                    current = Change("item", serverSeq = 7, record = buildJsonObject { put("id", "i1") }),
                )

            GearJson.decodeFromString<MutationResult>(GearJson.encodeToString(result)) shouldBe result
            result.result.isApplied shouldBe false
        }

        test("the results of a push survive a round trip") {
            val response =
                PushResponse(
                    listOf(
                        MutationResult(
                            mutationId = "m1",
                            result = MutationStatus.APPLIED,
                            updatedAt = Instant.parse("2026-12-29T10:00:00.123456Z"),
                        ),
                    ),
                )

            GearJson.decodeFromString<PushResponse>(GearJson.encodeToString(response)) shouldBe response
        }

        test("a reason from a newer server does not break the client") {
            val json = """{"mutationId":"m1","result":"REJECTED","reason":"QUOTA_EXCEEDED"}"""

            GearJson.decodeFromString<MutationResult>(json).reason shouldBe RejectionReason.UNKNOWN
        }

        test("a change is either a record or a tombstone") {
            val record = JsonObject(mapOf("id" to JsonPrimitive("i1")))
            val tombstone = Tombstone("i1", Instant.parse("2026-12-29T10:00:00Z"))

            shouldThrow<IllegalArgumentException> { Change("item", 1) }
            shouldThrow<IllegalArgumentException> { Change("item", 1, record, tombstone) }
        }

        test("a pull survives a round trip") {
            val response =
                PullResponse(
                    changes =
                        listOf(
                            Change("item", 3, record = JsonObject(mapOf("id" to JsonPrimitive("i1")))),
                            Change("kit", 4, tombstone = Tombstone("k1", Instant.parse("2026-12-29T10:00:00Z"))),
                        ),
                    next = 4,
                    hasMore = false,
                )

            GearJson.decodeFromString<PullResponse>(GearJson.encodeToString(response)) shouldBe response
        }
    })
