package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.contract.carabiner
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

class GearItemRulesSpec :
    FunSpec({
        test("a complete item has no problems") {
            GearItemRules.problems(carabiner) shouldBe emptySet()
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
                GearItemProblem.INVALID_ATTRIBUTES to
                    carabiner.copy(attributes = mapOf("carabiner.gateType" to "MAGIC")),
                GearItemProblem.TEXT_TOO_LONG to carabiner.copy(notes = "x".repeat(10_001)),
            ) { (problem, item) -> GearItemRules.problems(item) shouldBe setOf(problem) }
        }
    })
