package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.matches
import com.floribe2000.climbinggear.client.inventory.api.statusesByUrgency
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.client.testTime
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate

class ItemListOptionsSpec :
    FunSpec({
        fun row(
            tag: String,
            item: GearItem = gearItem(tag, tagId = tag),
            firstUse: LocalDate = LocalDate(2026, 6, 1),
        ) = item.copy(firstUseDate = firstUse).withStatus(listOf(material()), testDay, dueSoonWindowDays = 30)

        val overdue = row("A10", firstUse = LocalDate(2024, 1, 1))
        val fine = row("A2")
        val retired = row("A1", gearItem("A1", tagId = "A1", condition = Condition.RETIRED))

        fun tags(
            options: ItemListOptions,
            vararg rows: ItemWithStatus = arrayOf(overdue, fine, retired),
        ) = options.select(rows.toList()).map { it.item.tagId }

        test("without options everything is sorted by tag") {
            tags(ItemListOptions()) shouldBe listOf("A1", "A2", "A10")
        }

        test("the most urgent check comes first, and what is never checked again comes last") {
            tags(ItemListOptions(sort = ItemSort.NEXT_CHECK)) shouldBe listOf("A10", "A2", "A1")
        }

        test("filters for category, status and text are combined") {
            tags(ItemListOptions(status = DerivedStatus.CHECK_OVERDUE)) shouldBe listOf("A10")
            tags(ItemListOptions(status = DerivedStatus.CHECK_OVERDUE, query = "a2")) shouldBe emptyList()
            tags(ItemListOptions(category = Category.CARABINER)) shouldBe listOf("A1", "A2", "A10")
            tags(ItemListOptions(category = Category.ROPE)) shouldBe emptyList()
        }

        test("a kit limits the list to its items, unless it has been deleted") {
            val kit =
                Kit("k1", fine.item.owner, "Rack", itemIds = listOf("A2"), createdAt = testTime, updatedAt = testTime)
            val options = ItemListOptions(kitId = "k1")

            options.select(listOf(overdue, fine), listOf(kit)) shouldBe listOf(fine)
            options.select(listOf(fine, overdue), kits = emptyList()) shouldBe listOf(fine, overdue)
        }

        test("a missing date is found even if something else is more urgent") {
            val damaged = gearItem("B1", tagId = "B1", condition = Condition.DAMAGED)
            val row = damaged.withStatus(listOf(material()), testDay, dueSoonWindowDays = 30)

            tags(ItemListOptions(status = DerivedStatus.MISSING_DATA), row, fine) shouldBe listOf("B1")
            tags(ItemListOptions(status = DerivedStatus.DO_NOT_USE), row, fine) shouldBe listOf("B1")
        }

        test("the search finds every word anywhere") {
            val item = gearItem("i1").copy(brand = "Petzl", model = "Spirit", manufacturerSerial = "21K 0034567")

            item.matches("") shouldBe true
            item.matches("spi a1") shouldBe true
            item.matches("petzl 4567") shouldBe true
            // Otherwise a search for the tag 567 would find it as well.
            item.matches("567") shouldBe false
            item.matches("petzl rope") shouldBe false
        }

        test("an item is found by the tag and the serial number of its part") {
            val carabiner = gearPart("Carabiner").copy(tagId = "K7", manufacturerSerial = "22B 0001")
            val item = gearItem("i1", tagId = "G1").copy(brand = "Petzl", parts = listOf(gearPart("Sling"), carabiner))

            item.matches("petzl k7") shouldBe true
            item.matches("0001") shouldBe true
            item.matches("001") shouldBe false
        }

        test("items of one model form a group with the most urgent status") {
            fun spirit(
                tag: String,
                brand: String,
            ) = gearItem(tag, tagId = tag).copy(brand = brand, model = "Spirit")
            val rows =
                listOf(
                    row("Q1", spirit("Q1", "Petzl")),
                    row("X1"),
                    row("Q2", spirit("Q2", "petzl "), firstUse = LocalDate(2024, 1, 1)),
                )

            val groups = rows.groupedByModel()

            groups.map { group -> group.items.map { it.item.tagId } } shouldBe listOf(listOf("Q1", "Q2"), listOf("X1"))
            groups.map { it.shownStatuses } shouldBe listOf(setOf(DerivedStatus.CHECK_OVERDUE), setOf(DerivedStatus.OK))
        }

        test("a group does not hide that data is missing") {
            val damaged =
                gearItem(
                    "B1",
                    tagId = "B1",
                    condition = Condition.DAMAGED,
                ).withStatus(listOf(material()), testDay, dueSoonWindowDays = 30)

            listOf(damaged, fine).groupedByModel().single().shownStatuses shouldBe
                setOf(DerivedStatus.DO_NOT_USE, DerivedStatus.MISSING_DATA)
        }

        test("without brand and model only items with the same name form a group") {
            fun named(
                id: String,
                name: String?,
            ) = row(id, gearItem(id, tagId = id).copy(name = name))
            val rows = listOf(named("A1", "Blue"), named("A2", "Red"), named("A3", "Blue"), named("A4", null))

            rows.groupedByModel().map { group -> group.items.map { it.item.tagId } } shouldBe
                listOf(listOf("A1", "A3"), listOf("A2"), listOf("A4"))
        }

        test("every status has a place in the order of urgency") {
            statusesByUrgency shouldContainExactlyInAnyOrder DerivedStatus.entries
        }
    })
