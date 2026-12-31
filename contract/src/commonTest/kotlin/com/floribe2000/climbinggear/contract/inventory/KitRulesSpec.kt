package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlin.time.Instant

class KitRulesSpec :
    FunSpec({
        val time = Instant.parse("2026-12-30T10:00:00Z")
        val rope = Ids.new()
        val kit =
            Kit(Ids.new(), OwnerRef.user("u1"), "Rack", itemIds = listOf(rope), createdAt = time, updatedAt = time)

        test("a kit needs a name, but no items") {
            KitRules.problems(kit).shouldBeEmpty()
            KitRules.problems(kit.copy(itemIds = emptyList())).shouldBeEmpty()
            KitRules.problems(kit.copy(name = " ")) shouldBe setOf(KitProblem.NAME_MISSING)
        }

        test("limits") {
            val ids = List(KitRules.MAX_ITEMS + 1) { Ids.new() }
            KitRules.problems(kit.copy(itemIds = ids.drop(1))).shouldBeEmpty()
            KitRules.problems(kit.copy(itemIds = ids)) shouldBe setOf(KitProblem.TOO_MANY_ITEMS)
            KitRules.problems(kit.copy(name = "x".repeat(KitRules.MAX_NAME_LENGTH + 1))) shouldBe
                setOf(KitProblem.TEXT_TOO_LONG)
            KitRules.problems(kit.copy(description = "x".repeat(KitRules.MAX_DESCRIPTION_LENGTH + 1))) shouldBe
                setOf(KitProblem.TEXT_TOO_LONG)
        }

        test("every id is valid and occurs once") {
            KitRules.problems(kit.copy(id = "x")) shouldBe setOf(KitProblem.INVALID_ID)
            KitRules.problems(kit.copy(itemIds = listOf(rope, "x"))) shouldBe setOf(KitProblem.INVALID_ITEMS)
            KitRules.problems(kit.copy(itemIds = listOf(rope, rope))) shouldBe setOf(KitProblem.INVALID_ITEMS)
        }

        test("a problem that was there before does not prevent other changes") {
            val old = kit.copy(name = "")
            KitRules.problems(old.copy(itemIds = emptyList()), before = old).shouldBeEmpty()
        }
    })
