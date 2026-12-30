package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.client.testTime
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate

class ItemFormSpec :
    FunSpec({
        val valid = ItemForm(tagId = " a 12 ", category = Category.ROPE, materialId = material().id)

        test("tag, category and material are required") {
            ItemForm(tagId = "  ").errors() shouldContainExactlyInAnyOrder
                listOf(ItemFormError.TAG_MISSING, ItemFormError.CATEGORY_MISSING, ItemFormError.MATERIAL_MISSING)
            valid.errors().shouldBeEmpty()
        }

        test("a new item follows the rules of the contract") {
            val item =
                valid
                    .copy(brand = " Petzl ", notes = " ")
                    .toNewItem(OwnerRef.user(testUser.id), testTime, testDay)

            GearItemRules.problems(item, testDay).shouldBeEmpty()
            item.tagId shouldBe "A 12"
            item.brand shouldBe "Petzl"
            item.notes shouldBe null
        }

        test("a copy has the general properties, but nothing that belongs to the single piece") {
            val original =
                gearItem("i1", condition = Condition.RETIRED).copy(
                    brand = "Petzl",
                    model = "Spirit",
                    name = "Short",
                    purchaseDate = testDay,
                    manufactureDate = testDay,
                    firstUseDate = testDay,
                    notes = "Has a scratch",
                    lastInspectionDate = testDay,
                    retiredAt = testDay,
                    retiredReason = "Lost",
                )
            val copy = original.toFormOfCopy()

            copy.errors() shouldBe setOf(ItemFormError.TAG_MISSING)
            val item = copy.copy(tagId = "A13").toNewItem(original.owner, testTime, testDay)
            item shouldBe
                gearItem(item.id, tagId = "A13").copy(brand = "Petzl", model = "Spirit", name = "Short")
        }

        test("only edited fields are changed, so that news from other devices survive") {
            val opened = gearItem("i1").copy(brand = "Petzl", notes = "old")
            val initial = opened.toForm()
            val changedMeanwhile = opened.copy(notes = "from another device", firstUseDate = LocalDate(2025, 1, 1))

            val saved = initial.copy(brand = "").applyTo(changedMeanwhile, initial, testDay)

            saved shouldBe changedMeanwhile.copy(brand = null)
        }

        test("a date can be removed") {
            val item = gearItem("i1").copy(purchaseDate = LocalDate(2025, 1, 1))
            val initial = item.toForm()

            initial.copy(purchaseDate = null).applyTo(item, initial, testDay).purchaseDate shouldBe null
        }

        test("retiring an item records the day, and taking it back removes it") {
            val item = gearItem("i1")
            val retired = item.toForm().copy(condition = Condition.RETIRED).applyTo(item, item.toForm(), testDay)
            retired.retiredAt shouldBe testDay

            val back = retired.toForm().copy(condition = Condition.GOOD).applyTo(retired, retired.toForm(), testDay)
            back.retiredAt shouldBe null
        }

        test("the search finds every word anywhere") {
            val item = gearItem("i1").copy(brand = "Petzl", model = "Spirit")

            item.matches("") shouldBe true
            item.matches("spi a1") shouldBe true
            item.matches("petzl rope") shouldBe false
        }
    })
