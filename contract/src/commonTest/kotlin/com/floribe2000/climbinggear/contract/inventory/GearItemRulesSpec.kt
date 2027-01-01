package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.contract.MATERIAL_ID
import com.floribe2000.climbinggear.contract.carabiner
import com.floribe2000.climbinggear.contract.date
import com.floribe2000.climbinggear.core.Ids
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

class GearItemRulesSpec :
    FunSpec({
        val today = date("2026-06-01")
        val sling = GearPart(Ids.new(), "Sling", Category.SLING, MATERIAL_ID, manufactureDate = date("2026-01-01"))

        fun withPart(part: GearPart) = carabiner.copy(parts = listOf(part))

        test("a complete item has no problems") {
            GearItemRules.problems(carabiner, today) shouldBe emptySet()
            GearItemRules.problems(
                carabiner.copy(parts = List(10) { sling.copy(id = Ids.new(), tagId = "A$it") }),
                today,
            ) shouldBe
                emptySet()
        }

        test("it can already be tomorrow where the user is") {
            GearItemRules.problems(carabiner.copy(purchaseDate = date("2026-06-02")), today) shouldBe emptySet()
        }

        test("values from a newer version do not keep the user from editing something else") {
            val before = carabiner.copy(category = Category.UNKNOWN)

            GearItemRules.problems(before.copy(notes = "Edited"), today, before) shouldBe emptySet()
            GearItemRules.problems(before.copy(tagId = ""), today, before) shouldBe
                setOf(GearItemProblem.INVALID_TAG_ID)
        }

        context("problems are found") {
            withData(
                nameFn = { (problem, _) -> problem.name },
                GearItemProblem.INVALID_ID to carabiner.copy(materialId = "aluminium"),
                GearItemProblem.INVALID_TAG_ID to carabiner.copy(tagId = ""),
                GearItemProblem.INVALID_TAG_ID to carabiner.copy(tagId = "a12"),
                GearItemProblem.UNKNOWN_CATEGORY to carabiner.copy(category = Category.UNKNOWN),
                GearItemProblem.UNKNOWN_CONDITION to carabiner.copy(condition = Condition.UNKNOWN),
                GearItemProblem.INVALID_CHECK_INTERVAL to carabiner.copy(checkIntervalDaysOverride = 0),
                GearItemProblem.INVALID_LIFETIME to
                    carabiner.copy(maxLifetimeFromManufactureDaysOverride = Int.MAX_VALUE),
                GearItemProblem.DATE_IN_FUTURE to carabiner.copy(firstUseDate = date("2062-06-01")),
                GearItemProblem.INVALID_ATTRIBUTES to
                    carabiner.copy(attributes = mapOf("carabiner.gateType" to "MAGIC")),
                GearItemProblem.TEXT_TOO_LONG to carabiner.copy(manufacturerSerial = "1".repeat(201)),
                GearItemProblem.TEXT_TOO_LONG to carabiner.copy(notes = "x".repeat(10_001)),
                GearItemProblem.INVALID_ID to withPart(sling.copy(id = "sling")),
                GearItemProblem.INVALID_ID to withPart(sling.copy(materialId = "nylon")),
                GearItemProblem.UNKNOWN_CATEGORY to withPart(sling.copy(category = Category.UNKNOWN)),
                GearItemProblem.INVALID_LIFETIME to withPart(sling.copy(maxLifetimeFromManufactureDaysOverride = 0)),
                GearItemProblem.DATE_IN_FUTURE to withPart(sling.copy(manufactureDate = date("2062-06-01"))),
                GearItemProblem.DATE_IN_FUTURE to withPart(sling.copy(firstUseDate = date("2062-06-01"))),
                GearItemProblem.TEXT_TOO_LONG to withPart(sling.copy(name = "x".repeat(201))),
                GearItemProblem.TEXT_TOO_LONG to withPart(sling.copy(notes = "x".repeat(1_001))),
                GearItemProblem.TEXT_TOO_LONG to withPart(sling.copy(manufacturerSerial = "1".repeat(201))),
                GearItemProblem.INVALID_TAG_ID to withPart(sling.copy(tagId = "")),
                GearItemProblem.INVALID_TAG_ID to withPart(sling.copy(tagId = "a12")),
                GearItemProblem.INVALID_PARTS to withPart(sling.copy(name = " ")),
                GearItemProblem.INVALID_PARTS to carabiner.copy(parts = listOf(sling, sling)),
                GearItemProblem.INVALID_PARTS to carabiner.copy(parts = List(11) { sling.copy(id = Ids.new()) }),
            ) { (problem, item) -> GearItemRules.problems(item, today) shouldBe setOf(problem) }
        }
    })
