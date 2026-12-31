package com.floribe2000.climbinggear.contract.gearconfig

import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.Ids
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import kotlin.time.Instant

class MaterialRulesSpec :
    FunSpec({
        val material = Material(id = Ids.new(), name = "Steel", updatedAt = Instant.parse("2026-12-31T10:00:00Z"))

        test("a complete material has no problems") {
            val limited =
                material.copy(
                    description = "Ice screws",
                    checkIntervalDays = 1,
                    wornCheckIntervalDays = 30,
                    maxLifetimeFromManufactureDays = GearItemRules.MAX_DAYS,
                    maxLifetimeFromFirstUseDays = 1826,
                )

            listOf(material, limited).flatMap(MaterialRules::problems) shouldContainExactly emptyList()
        }

        listOf(
            material.copy(id = "steel") to MaterialProblem.INVALID_ID,
            material.copy(name = " ") to MaterialProblem.NAME_MISSING,
            material.copy(name = "x".repeat(201)) to MaterialProblem.TEXT_TOO_LONG,
            material.copy(description = "x".repeat(1_001)) to MaterialProblem.TEXT_TOO_LONG,
            material.copy(checkIntervalDays = 0) to MaterialProblem.INVALID_DAYS,
            material.copy(wornCheckIntervalDays = -1) to MaterialProblem.INVALID_DAYS,
            material.copy(maxLifetimeFromManufactureDays = 36_501) to MaterialProblem.INVALID_DAYS,
            material.copy(maxLifetimeFromFirstUseDays = 0) to MaterialProblem.INVALID_DAYS,
        ).forEachIndexed { index, (invalid, problem) ->
            test("problem ${index + 1}: $problem") {
                MaterialRules.problems(invalid) shouldContainExactly setOf(problem)
            }
        }
    })
