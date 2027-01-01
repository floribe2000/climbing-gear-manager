package com.floribe2000.climbinggear.contract.export

import com.floribe2000.climbinggear.contract.ITEM_ID
import com.floribe2000.climbinggear.contract.carabiner
import com.floribe2000.climbinggear.contract.date
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.metal
import com.floribe2000.climbinggear.contract.timestamp
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Instant

class GearExportSpec :
    FunSpec({
        fun inspection(
            id: String,
            itemId: String,
            day: String,
        ) = Inspection(
            id = id,
            owner = OwnerRef.user("u1"),
            itemId = itemId,
            inspectedAt = date(day),
            inspectorId = "u1",
            outcome = InspectionOutcome.PASS,
            resultingCondition = Condition.GOOD,
            createdAt = timestamp,
            updatedAt = timestamp,
        )

        fun session(
            id: String,
            day: String,
        ) = InspectionSession(
            id = id,
            owner = OwnerRef.user("u1"),
            title = "Annual check",
            startedAt = Instant.parse("${day}T10:00:00Z"),
            createdAt = timestamp,
            updatedAt = timestamp,
        )

        val kit =
            Kit(
                "k1",
                OwnerRef.user("u1"),
                "Rack",
                itemIds = listOf(ITEM_ID),
                createdAt = timestamp,
                updatedAt = timestamp,
            )
        val textile = metal.copy(id = "textile")
        val item = carabiner.copy(parts = listOf(GearPart("p1", "Sling", Category.SLING, textile.id)))
        val export =
            GearExport.of(
                exportedAt = timestamp,
                materials = listOf(metal, metal.copy(id = "unused"), textile),
                items = listOf(item),
                kits = listOf(kit),
                inspections =
                    listOf(
                        inspection("new", ITEM_ID, "2026-12-01"),
                        inspection("old", ITEM_ID, "2025-12-01"),
                        inspection("orphan", "deleted item", "2026-12-01"),
                    ),
                sessions = listOf(session("this year", "2026-12-01"), session("last year", "2025-12-01")),
            )

        test("the file contains what belongs to the items, with the oldest inspection first") {
            export.materials shouldContainExactly listOf(metal, textile)
            export.items shouldContainExactly listOf(item)
            export.kits shouldContainExactly listOf(kit)
            export.inspections.map { it.id } shouldContainExactly listOf("old", "new")
            export.sessions.map { it.id } shouldContainExactly listOf("last year", "this year")
        }

        test("the file names its format and can be read again") {
            val json = GearJson.encodeToString(export)

            GearJson
                .parseToJsonElement(json)
                .jsonObject
                .getValue("formatVersion")
                .jsonPrimitive.content shouldBe "1"
            GearJson.decodeFromString<GearExport>(json) shouldBe export
        }
    })
