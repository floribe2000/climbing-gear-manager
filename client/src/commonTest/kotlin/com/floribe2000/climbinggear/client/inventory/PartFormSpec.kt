package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.client.testTime
import com.floribe2000.climbinggear.client.textile
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.CheckRules
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.Ids
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.datetime.LocalDate

class PartFormSpec :
    FunSpec({
        val made = LocalDate(2024, 1, 1)
        val sling =
            gearPart("Sling", made).copy(
                tagId = "S1",
                manufacturerSerial = "22B",
                maxLifetimeFromManufactureDaysOverride = 3000,
                notes = "Short",
            )
        val item = gearItem(Ids.new()).copy(parts = listOf(sling, gearPart("Loop")))

        test("a part needs a name, a category and a material") {
            val form =
                ItemForm(
                    tagId = "A1",
                    category = Category.BELAY_DEVICE,
                    materialId = material().id,
                ).withNewPart()

            form.errors() shouldBe setOf(ItemFormError.PART_INVALID)
            form.partErrors().values.single() shouldContainExactlyInAnyOrder
                listOf(PartFormError.NAME_MISSING, PartFormError.CATEGORY_MISSING, PartFormError.MATERIAL_MISSING)
        }

        test("a new part starts with the dates of the item") {
            val part = ItemForm(manufactureDate = made, firstUseDate = testDay).withNewPart().parts.single()

            (part.manufactureDate to part.firstUseDate) shouldBe (made to testDay)
        }

        test("nothing is lost when a part is edited, and the rules of the contract are met") {
            val initial = item.toForm()
            val edited =
                initial
                    .copy(
                        parts = initial.parts.map { it.copy(name = " ${it.name} ") },
                    ).withMovedPart(sling.id, 1)

            val saved = edited.applyTo(item, initial, testDay)

            edited.errors(initial).shouldBeEmpty()
            saved shouldBe item.copy(parts = item.parts.reversed())
            GearItemRules.problems(saved, testDay).shouldBeEmpty()
        }

        test("a part cannot be moved out of the list, and one that is gone changes nothing") {
            val form = item.toForm()

            form.withMovedPart(sling.id, -1) shouldBe form
            form.withMovedPart(item.parts.last().id, 1) shouldBe form
            form.withMovedPart("gone", 1) shouldBe form
            form.withChangedPart("gone") { it.copy(name = "x") } shouldBe form
        }

        test("parts that were not edited keep what another device has changed") {
            val initial = item.toForm()
            val changedMeanwhile = item.copy(parts = listOf(sling))

            initial.copy(brand = "Petzl").applyTo(changedMeanwhile, initial, testDay).parts shouldBe listOf(sling)
        }

        test("a category from a newer version can stay until the parts are changed") {
            val initial = item.copy(parts = listOf(sling.copy(category = Category.UNKNOWN))).toForm()

            initial.copy(notes = "x").partErrors(initial).shouldBeEmpty()
            initial.withNewPart().partErrors(initial).getValue(sling.id) shouldBe setOf(PartFormError.CATEGORY_MISSING)
        }

        test("a copy has the same parts without dates and notes, and every new item has parts of its own") {
            val items =
                item
                    .toFormOfCopy()
                    .copy(tagId = "A1", count = "2")
                    .toNewItems(item.owner, testTime, testDay)

            items.forEach { copy ->
                copy.parts.map { it.copy(id = "") } shouldBe
                    item.parts.map {
                        it.copy(
                            id = "",
                            tagId = null,
                            manufacturerSerial = null,
                            manufactureDate = null,
                            notes = null,
                        )
                    }
            }
            (items + item).flatMap { it.parts }.map { it.id }.distinct() shouldHaveSize 6
        }

        test("several new items do not share the tag and the serial number of a part") {
            val form = item.toForm().copy(tagId = "A1")

            fun marks(count: String) =
                form.copy(count = count).toNewItems(item.owner, testTime, testDay).map { new ->
                    new.parts.first().run { tagId to manufacturerSerial }
                }

            marks("1") shouldBe listOf("S1" to "22B")
            marks("2") shouldBe List(2) { null to null }

            // Capital letters need more places. The field is hidden for several items.
            val tooLong = form.copy(parts = listOf(sling.copy(tagId = "ß".repeat(32)).toForm()))
            tooLong.errors() shouldBe setOf(ItemFormError.PART_INVALID)
            tooLong.copy(count = "2").errors().shouldBeEmpty()
        }

        test("a tag that is used more than once is pointed out, also within the item") {
            val (first, second) = item.toForm().parts
            val form = item.toForm().copy(tagId = "G1", parts = listOf(first, second.copy(tagId = " k7 ")))

            form.partsWithTagOf(emptySet()).shouldBeEmpty()
            form.partsWithTagOf(setOf("K7")) shouldBe setOf(second.id)
            form.copy(tagId = "s1").partsWithTagOf(emptySet()) shouldBe setOf(first.id)
            form
                .toNewItems(item.owner, testTime, testDay)
                .single()
                .parts
                .last()
                .tagId shouldBe "K7"
        }

        test("turning the entry into a part keeps the date by which it has to be replaced") {
            val materials = listOf(material(), textile())
            val before = gearItem("i1").copy(materialId = textile().id, manufactureDate = made, firstUseDate = testDay)
            val initial = before.toForm()
            val split = EntryAsPart("Sling", Category.SLING, material().id, manufactureDate = LocalDate(2023, 1, 1))

            fun retireBy(item: GearItem) = CheckRules.firstToRetire(CheckRules.components(item, materials))

            val after = split.applyTo(initial).applyTo(before, initial, testDay)

            retireBy(after)?.retireBy shouldBe retireBy(before)?.retireBy
            retireBy(after)?.part?.name shouldBe "Sling"
            after.materialId shouldBe material().id
            after.manufactureDate shouldBe LocalDate(2023, 1, 1)
            after.firstUseDate shouldBe testDay
            initial.isLimited(textile()) shouldBe true
            initial.isLimited(material()) shouldBe false
        }

        test("a part that becomes an item keeps everything that is known about it") {
            val form =
                item
                    .copy(
                        condition = Condition.WORN,
                        checkIntervalDaysOverride = 90,
                    ).toFormOfPart(sling.id)
                    .shouldNotBeNull()

            val new = form.toNewItems(item.owner, testTime, testDay).single()

            new shouldBe
                gearItem(new.id, tagId = "S1", condition = Condition.WORN).copy(
                    category = sling.category,
                    materialId = sling.materialId,
                    name = "Sling",
                    manufacturerSerial = "22B",
                    manufactureDate = made,
                    checkIntervalDaysOverride = 90,
                    maxLifetimeFromManufactureDaysOverride = 3000,
                    notes = "Short",
                    createdAt = testTime,
                    updatedAt = testTime,
                )
            item.copy(condition = Condition.RETIRED).toFormOfPart(sling.id)?.condition shouldBe Condition.DAMAGED
            item.toFormOfPart("gone").shouldBeNull()
        }

        test("a replaced part is a new piece in the same place") {
            val replaced =
                item.withReplacedPart(
                    sling.id,
                    Replacement("s2", " ", testDay, firstUseDate = null, notes = " "),
                )

            replaced.parts.first().id shouldNotBe sling.id
            replaced shouldBe
                item.copy(
                    parts =
                        listOf(
                            sling.copy(
                                id = replaced.parts.first().id,
                                tagId = "S2",
                                manufacturerSerial = null,
                                manufactureDate = testDay,
                                firstUseDate = null,
                                notes = null,
                            ),
                            item.parts.last(),
                        ),
                )
        }
    })
