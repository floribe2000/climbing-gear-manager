package com.floribe2000.climbinggear.contract

import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.RecordPatch
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

class RecordFormatSpec :
    FunSpec({
        val owner = OwnerRef.user("u1")
        val fullItem =
            carabiner.copy(
                attributes = mapOf("carabiner.gateType" to "SCREW"),
                purchaseDate = date("2026-01-01"),
                notes = "First rack",
                parts = listOf(GearPart("p1", "Sling", Category.SLING, MATERIAL_ID, firstUseDate = date("2026-01-01"))),
            )
        val question =
            ChecklistQuestion(
                id = "q1",
                category = Category.ROPE,
                text = LocalizedText("Sheath damage?", "Mantel beschädigt?"),
                type = QuestionType.CHOICE,
                choices =
                    listOf(
                        QuestionChoice(LocalizedText("none", "keine")),
                        QuestionChoice(LocalizedText("no sheath", "kein Mantel"), remembered = true),
                        QuestionChoice(LocalizedText("deep", "tief"), fails = true),
                    ),
                updatedAt = timestamp,
            )
        val inspection =
            Inspection(
                id = "i1",
                owner = owner,
                itemId = ITEM_ID,
                inspectedAt = date("2026-06-01"),
                inspectorId = "u1",
                outcome = InspectionOutcome.PASS_WITH_WEAR,
                resultingCondition = Condition.WORN,
                answers = listOf(InspectionAnswer("q1", "Length?", valueNumber = 59.5)),
                createdAt = timestamp,
                updatedAt = timestamp,
            )

        fun <T> roundTrip(
            serializer: KSerializer<T>,
            value: T,
        ) = GearJson.decodeFromString(serializer, GearJson.encodeToString(serializer, value))

        test("every record survives a round trip") {
            val kit = Kit("k1", owner, "Rack", itemIds = listOf("b", "a"), createdAt = timestamp, updatedAt = timestamp)
            val session =
                InspectionSession("s1", owner, "2026", timestamp, createdAt = timestamp, updatedAt = timestamp)
            val settings =
                UserSettings(
                    id = "u1",
                    owner = owner,
                    timezone = "Europe/Berlin",
                    locale = "de",
                    createdAt = timestamp,
                    updatedAt = timestamp,
                )
            val club = Club("c1", OwnerRef.club("c1"), "Climbers", createdAt = timestamp, updatedAt = timestamp)
            val membership = ClubMembership("m1", owner, clubId = "c1", createdAt = timestamp, updatedAt = timestamp)
            val me = MeResponse(UserInfo("u1", "anna", roles = setOf(Roles.ADMIN)), minClientVersion = 1)

            roundTrip(GearItem.serializer(), fullItem) shouldBe fullItem
            roundTrip(Kit.serializer(), kit) shouldBe kit
            roundTrip(InspectionSession.serializer(), session) shouldBe session
            roundTrip(Inspection.serializer(), inspection) shouldBe inspection
            roundTrip(ChecklistQuestion.serializer(), question) shouldBe question
            roundTrip(Material.serializer(), metal) shouldBe metal
            roundTrip(UserSettings.serializer(), settings) shouldBe settings
            roundTrip(Club.serializer(), club) shouldBe club
            roundTrip(ClubMembership.serializer(), membership) shouldBe membership
            roundTrip(MeResponse.serializer(), me) shouldBe me
        }

        test("an item is written the way the API documents it") {
            GearJson
                .encodeToJsonElement(
                    GearItem.serializer(),
                    carabiner,
                ).jsonObject.keys shouldContainExactlyInAnyOrder
                listOf(
                    "id",
                    "owner",
                    "tagId",
                    "category",
                    "materialId",
                    "checkIntervalDaysOverride",
                    "maxLifetimeFromManufactureDaysOverride",
                    "brand",
                    "model",
                    "name",
                    "manufacturerSerial",
                    "attributes",
                    "purchaseDate",
                    "manufactureDate",
                    "firstUseDate",
                    "condition",
                    "lastInspectionDate",
                    "notes",
                    "retiredAt",
                    "retiredReason",
                    "parts",
                    "createdAt",
                    "updatedAt",
                    "deletedAt",
                )
        }

        test("optional fields can be missing") {
            val json =
                """
                {"id":"$ITEM_ID","owner":{"type":"USER","id":"u1"},"tagId":"A12","category":"CARABINER",
                "materialId":"$MATERIAL_ID","condition":"GOOD","createdAt":"2026-12-29T10:00:00Z",
                "updatedAt":"2026-12-29T10:00:00Z"}
                """.trimIndent()

            GearJson.decodeFromString(GearItem.serializer(), json) shouldBe carabiner
        }

        test("values from a newer version are readable and are not overwritten by an unrelated edit") {
            val stored = GearJson.encodeToJsonElement(GearItem.serializer(), carabiner).jsonObject
            val newer = JsonObject(stored + ("category" to JsonPrimitive("DRONE")) + ("color" to JsonPrimitive("red")))

            val item = GearJson.decodeFromJsonElement(GearItem.serializer(), newer)
            val edited = item.copy(notes = "Edited")
            val changes = RecordPatch.changedFields(GearItem.ENTITY, GearItem.serializer(), item, edited)

            item.category shouldBe Category.UNKNOWN
            changes shouldBe JsonObject(mapOf("notes" to JsonPrimitive("Edited")))
        }

        test("clients cannot change the last inspection date") {
            val edited = carabiner.copy(lastInspectionDate = date("2026-06-01"))

            RecordPatch.changedFields(GearItem.ENTITY, GearItem.serializer(), carabiner, edited) shouldBe
                JsonObject(emptyMap())
        }

        test("an update cannot move an inspection to another owner, item or inspector") {
            val stored = GearJson.encodeToJsonElement(Inspection.serializer(), inspection).jsonObject
            val forged =
                inspection.copy(owner = OwnerRef.user("victim"), itemId = MATERIAL_ID, inspectorId = "victim")
            val changes = GearJson.encodeToJsonElement(Inspection.serializer(), forged).jsonObject

            RecordPatch.apply(Inspection.ENTITY, stored, changes) shouldBe stored
        }

        test("entity names are unique") {
            listOf(
                GearItem.ENTITY,
                Kit.ENTITY,
                Inspection.ENTITY,
                InspectionSession.ENTITY,
                ChecklistQuestion.ENTITY,
                Material.ENTITY,
                UserSettings.ENTITY,
                Club.ENTITY,
                ClubMembership.ENTITY,
            ).map { it.name }.shouldBeUnique()
        }
    })
