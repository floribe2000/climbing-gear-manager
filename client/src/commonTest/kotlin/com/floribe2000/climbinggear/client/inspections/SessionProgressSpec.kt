package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.inspection
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.withStatus
import com.floribe2000.climbinggear.client.kit
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.session
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.hours

class SessionProgressSpec :
    FunSpec({
        fun row(item: GearItem) = item.withStatus(listOf(material()), testDay, dueSoonWindowDays = 30)

        fun List<ItemWithStatus>.ids() = map { it.item.id }

        val items =
            listOf(
                gearItem("a"),
                gearItem("b"),
                gearItem("c"),
                gearItem("retired", condition = Condition.RETIRED),
            ).map(::row).associateBy { it.item.id }

        test("an item is done as soon as it has an inspection of the session") {
            val progress =
                progress(session("s1", "a", "gone", "b", "c", "retired"), items, listOf(inspection("n1", "b", "s1")))

            progress.items.map { it.row.item.id } shouldContainExactly listOf("a", "b", "c", "retired")
            progress.done shouldBe 1
            progress.total shouldBe 3
            progress.open shouldBe 2
        }

        test("an item that was retired by its check still counts") {
            val progress =
                progress(
                    session("s1", "a", "retired"),
                    items,
                    listOf(inspection("n1", "retired", "s1", InspectionOutcome.RETIRE)),
                )
            progress.done shouldBe 1
            progress.total shouldBe 2
        }

        test("of several inspections of an item the last one counts") {
            val first = inspection("n1", "a", "s1", InspectionOutcome.FAIL)
            val second = inspection("n0", "a", "s1").copy(createdAt = first.createdAt + 1.hours)
            val progress = progress(session("s1", "a"), items, listOf(second, first))
            progress.items
                .single()
                .inspection
                ?.id shouldBe "n0"
        }

        test("skipped items come again at the end") {
            val session = session("s1", "a", "b", "c", "retired")
            val open = progress(session, items, emptyList())
            open.nextOpen() shouldBe "a"
            open.nextOpen("a") shouldBe "b"
            open.nextOpen("c") shouldBe "a"

            val oneLeft = progress(session, items, listOf(inspection("n1", "a", "s1"), inspection("n2", "c", "s1")))
            oneLeft.nextOpen() shouldBe "b"
            oneLeft.nextOpen("b").shouldBeNull()
        }

        test("identical items are checked one after the other") {
            listOf(
                gearItem("1", "A10").copy(brand = "Petzl", model = "Spirit"),
                gearItem("2", "A3").copy(brand = "DMM", model = "Shield"),
                gearItem("3", "A2").copy(brand = "petzl", model = "spirit"),
                gearItem("4", "A1").copy(category = Category.ROPE),
            ).map(::row).sortedWith(itemsByModel).ids() shouldContainExactly listOf("4", "2", "3", "1")
        }

        test("the filter offers what is due, also if that is not known") {
            val soon = row(gearItem("soon").copy(firstUseDate = LocalDate(2026, 1, 1)))
            val later = row(gearItem("later").copy(firstUseDate = testDay))
            val unknown = row(gearItem("unknown"))
            // Its sling may have to be checked earlier, because the material is not known.
            val uncertain = row(gearItem("uncertain").copy(firstUseDate = testDay, parts = listOf(gearPart("Sling"))))
            val all = listOf(soon, later, unknown, uncertain)
            val kits = listOf(kit("k1", itemIds = arrayOf("later")))
            val nextCheck = checkNotNull(soon.nextCheck)

            SessionFilter(isDueOnly = true).select(all, kits, nextCheck).ids() shouldContainExactly
                listOf("soon", "unknown", "uncertain")
            SessionFilter(kitId = "k1").select(all, kits, testDay).ids() shouldContainExactly listOf("later")
            SessionFilter(category = Category.ROPE).select(all, kits, testDay).ids() shouldContainExactly emptyList()
        }
    })
