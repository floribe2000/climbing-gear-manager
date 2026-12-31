package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.testTime
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.inventory.KitRules
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

class KitFormSpec :
    FunSpec({
        val owner = OwnerRef.user(testUser.id)
        val kit =
            Kit("k1", owner, "Rack", itemIds = listOf("a", "b"), createdAt = testTime, updatedAt = testTime)

        test("a new kit gets trimmed texts and an id") {
            val created =
                KitForm(name = " Alpine ", description = " ", itemIds = listOf(Ids.new())).toNewKit(owner, testTime)

            created.name shouldBe "Alpine"
            created.description shouldBe null
            KitRules.problems(created).shouldBeEmpty()
        }

        test("only a name is needed, and there are not too many items") {
            KitForm(name = "Rack").isValid shouldBe true
            KitForm(name = " ").isValid shouldBe false
            KitForm(name = "Rack", itemIds = List(KitRules.MAX_ITEMS + 1) { "$it" }).isValid shouldBe false
        }

        test("items are added at the end, once") {
            val form = kit.toForm()
            form.toggle("c").itemIds shouldBe listOf("a", "b", "c")
            form.toggle("a").itemIds shouldBe listOf("b")
            form.addAll(listOf("b", "c", "d")).itemIds shouldBe listOf("a", "b", "c", "d")
        }

        test("changes from another device survive") {
            val initial = kit.toForm()
            val changedMeanwhile = kit.copy(name = "Sport rack", itemIds = listOf("b", "x", "c"))

            val saved =
                initial
                    .toggle("b")
                    .toggle("c")
                    .toggle("d")
                    .applyTo(changedMeanwhile, initial)

            saved shouldBe kit.copy(name = "Sport rack", itemIds = listOf("x", "c", "d"))
        }
    })
