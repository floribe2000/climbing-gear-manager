package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.kit
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate

class KitWithItemsSpec :
    FunSpec({
        fun row(
            id: String,
            condition: Condition = Condition.GOOD,
            firstUse: LocalDate? = LocalDate(2026, 6, 1),
        ) = gearItem(id, tagId = id, condition = condition)
            .copy(firstUseDate = firstUse)
            .withStatus(listOf(material()), testDay, dueSoonWindowDays = 30)

        val fine = row("fine")
        val overdue = row("overdue", firstUse = LocalDate(2024, 1, 1))
        val undated = row("undated", firstUse = null)
        val retired = row("retired", condition = Condition.RETIRED)

        suspend fun kitOf(vararg itemIds: String) =
            kitsWithItems(flowOf(listOf(kit("k1", "Rack", *itemIds))), flowOf(listOf(fine, overdue, undated, retired)))
                .first()
                .single()

        test("items keep the order of the kit, and deleted ones are skipped") {
            kitOf("overdue", "gone", "fine").items shouldBe listOf(overdue, fine)
        }

        test("a kit shows its most urgent status and that data is missing") {
            kitOf("fine").shownStatuses shouldBe setOf(DerivedStatus.OK)
            kitOf("fine", "undated", "overdue").shownStatuses shouldBe
                setOf(DerivedStatus.CHECK_OVERDUE, DerivedStatus.MISSING_DATA)
            kitOf().shownStatuses.shouldBeEmpty()
        }

        test("retired items only count if there are no others") {
            kitOf("retired", "fine").shownStatuses shouldBe setOf(DerivedStatus.OK)
            kitOf("retired").shownStatuses shouldBe setOf(DerivedStatus.RETIRED)
        }
    })
