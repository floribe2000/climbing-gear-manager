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
import io.kotest.matchers.collections.shouldHaveSize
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
                    .copy(brand = " Petzl ", manufacturerSerial = " 21k 0034567 ", notes = " ")
                    .toNewItems(OwnerRef.user(testUser.id), testTime, testDay)
                    .single()

            GearItemRules.problems(item, testDay).shouldBeEmpty()
            item.tagId shouldBe "A 12"
            item.brand shouldBe "Petzl"
            item.manufacturerSerial shouldBe "21k 0034567"
            item.notes shouldBe null
        }

        test("several items get consecutive tags and ids of their own") {
            val form = valid.copy(tagId = "q09", count = " 3 ", model = "Spirit", manufacturerSerial = "21K 1")

            form.errors().shouldBeEmpty()
            val items = form.toNewItems(OwnerRef.user(testUser.id), testTime, testDay)

            items.map { it.tagId } shouldBe listOf("Q09", "Q10", "Q11")
            items.map { it.model }.distinct() shouldBe listOf("Spirit")
            items.map { it.id }.distinct() shouldHaveSize 3
            // It belongs to one piece, so none of them gets it.
            items.map { it.manufacturerSerial }.distinct() shouldBe listOf(null)
        }

        test("several items need a number to count up and a sensible count") {
            valid.copy(tagId = "ROPE", count = "2").errors() shouldBe setOf(ItemFormError.TAG_WITHOUT_NUMBER)
            valid.copy(tagId = "A" + "9".repeat(31), count = "2").errors() shouldBe setOf(ItemFormError.TAG_TOO_LONG)
            listOf("", "0", "-1", "101", "x", "99999999999").forEach { count ->
                valid.copy(count = count).errors() shouldBe setOf(ItemFormError.COUNT_INVALID)
            }
        }

        test("attributes are checked against the category, and numbers may have a comma") {
            val form = valid.copy(attributes = mapOf("rope.lengthM" to "60", "rope.diameterMm" to " 9,8 "))
            form.errors().shouldBeEmpty()
            form.toNewItems(OwnerRef.user(testUser.id), testTime, testDay).single().attributes shouldBe
                mapOf("rope.lengthM" to "60", "rope.diameterMm" to "9.8")

            val wrong = valid.copy(attributes = mapOf("rope.lengthM" to "long", "sling.lengthCm" to "long"))
            wrong.errors() shouldBe setOf(ItemFormError.ATTRIBUTE_INVALID)
            wrong.invalidAttributes() shouldBe setOf("rope.lengthM")
        }

        test("editing an attribute keeps all others, also unknown ones") {
            val item =
                gearItem("i1").copy(
                    category = Category.ROPE,
                    attributes = mapOf("rope.lengthM" to "60", "rope.diameterMm" to "9.8", "rope.color" to "red"),
                )
            val initial = item.toForm()
            val form =
                initial.copy(
                    attributes = initial.attributes + ("rope.lengthM" to "") + ("sling.lengthCm" to "x"),
                )

            form.applyTo(item, initial, testDay).attributes shouldBe
                mapOf("rope.diameterMm" to "9.8", "rope.color" to "red")
        }

        test("an attribute that was typed and removed again counts as unchanged") {
            val item = gearItem("i1").copy(category = Category.ROPE)
            val initial = item.toForm()
            val form = initial.withAttribute("rope.lengthM", "6").withAttribute("rope.lengthM", "")
            form shouldBe initial

            val changedMeanwhile = item.copy(attributes = mapOf("rope.lengthM" to "60"))
            form.applyTo(changedMeanwhile, initial, testDay) shouldBe changedMeanwhile
        }

        test("another category means that all of its attributes are checked") {
            val initial =
                gearItem("i1").copy(category = Category.SLING, attributes = mapOf("rope.lengthM" to "long")).toForm()

            initial.errors(initial).shouldBeEmpty()
            initial.copy(category = Category.ROPE).errors(initial) shouldBe setOf(ItemFormError.ATTRIBUTE_INVALID)
        }

        test("values that an older app does not accept can stay, but not be entered") {
            val item = gearItem("i1").copy(attributes = mapOf("carabiner.gateType" to "MAGNETIC"))
            val initial = item.toForm()

            initial.copy(notes = "x").errors(initial).shouldBeEmpty()
            val longTag = item.copy(tagId = "A".repeat(40)).toForm()
            longTag.copy(notes = "x").errors(longTag).shouldBeEmpty()
            initial.copy(checkIntervalDays = "0").errors(initial) shouldBe setOf(ItemFormError.CHECK_INTERVAL_INVALID)
            initial.copy(lifetimeDays = "ten").errors(initial) shouldBe setOf(ItemFormError.LIFETIME_INVALID)
        }

        test("rules of the manufacturer can be set and removed") {
            val item = gearItem("i1").copy(checkIntervalDaysOverride = 180)
            val initial = item.toForm()

            val changed = initial.copy(checkIntervalDays = " ", lifetimeDays = " 3000 ").applyTo(item, initial, testDay)

            changed.checkIntervalDaysOverride shouldBe null
            changed.maxLifetimeFromManufactureDaysOverride shouldBe 3000
        }

        test("a copy has the general properties, but nothing that belongs to the single piece") {
            val original =
                gearItem("i1", condition = Condition.RETIRED).copy(
                    brand = "Petzl",
                    model = "Spirit",
                    name = "Short",
                    manufacturerSerial = "21K 0034567",
                    attributes = mapOf("carabiner.gateType" to "SCREW"),
                    checkIntervalDaysOverride = 180,
                    maxLifetimeFromManufactureDaysOverride = 3000,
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
            val item = copy.copy(tagId = "A13").toNewItems(original.owner, testTime, testDay).single()
            item shouldBe
                gearItem(item.id, tagId = "A13").copy(
                    brand = "Petzl",
                    model = "Spirit",
                    name = "Short",
                    attributes = mapOf("carabiner.gateType" to "SCREW"),
                    checkIntervalDaysOverride = 180,
                    maxLifetimeFromManufactureDaysOverride = 3000,
                )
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

            val initial = retired.toForm()
            val explained =
                initial
                    .copy(retiredAt = LocalDate(2026, 1, 2), retiredReason = "Fall")
                    .applyTo(retired, initial, testDay)
            explained.retiredAt shouldBe LocalDate(2026, 1, 2)
            explained.retiredReason shouldBe "Fall"

            val back =
                explained
                    .toForm()
                    .copy(
                        condition = Condition.GOOD,
                    ).applyTo(explained, explained.toForm(), testDay)
            back.retiredAt shouldBe null
            back.retiredReason shouldBe null
        }
    })
