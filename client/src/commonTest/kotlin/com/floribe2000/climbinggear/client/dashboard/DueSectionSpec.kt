package com.floribe2000.climbinggear.client.dashboard

import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.ItemComponent
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus

class DueSectionSpec :
    FunSpec({
        fun row(
            tag: String,
            status: DerivedStatus,
            nextCheck: Int? = null,
            retireBy: Int? = null,
            isMissingData: Boolean = false,
        ) = ItemWithStatus(
            item = gearItem(tag, tagId = tag),
            components =
                listOf(
                    ItemComponent(
                        null,
                        null,
                        retireBy?.let {
                            testDay.plus(it, DateTimeUnit.DAY)
                        },
                        isMissingData = false,
                    ),
                ),
            status = status,
            nextCheck = nextCheck?.let { testDay.plus(it, DateTimeUnit.DAY) },
            isMissingData = isMissingData,
        )

        fun List<ItemWithStatus>.tags() =
            dueSections().map { section ->
                section.status to
                    section.items.map { it.item.tagId }
            }

        test("the most urgent section comes first, and fine or retired items are left out") {
            listOf(
                row("A1", DerivedStatus.CHECK_DUE_SOON),
                row("A2", DerivedStatus.OK),
                row("A3", DerivedStatus.RETIRED),
                row("A4", DerivedStatus.DO_NOT_USE),
                row("A5", DerivedStatus.CHECK_OVERDUE),
            ).tags() shouldBe
                listOf(
                    DerivedStatus.DO_NOT_USE to listOf("A4"),
                    DerivedStatus.CHECK_OVERDUE to listOf("A5"),
                    DerivedStatus.CHECK_DUE_SOON to listOf("A1"),
                )
        }

        test("the date that matters for the section comes first") {
            listOf(
                row("A1", DerivedStatus.CHECK_OVERDUE, nextCheck = -1, retireBy = 40),
                row("A2", DerivedStatus.CHECK_OVERDUE, nextCheck = -9, retireBy = 50),
                row("A3", DerivedStatus.RETIRE_DUE, nextCheck = -9, retireBy = -1),
                row("A4", DerivedStatus.RETIRE_DUE, nextCheck = -1, retireBy = -9),
            ).tags() shouldBe
                listOf(
                    DerivedStatus.RETIRE_DUE to listOf("A4", "A3"),
                    DerivedStatus.CHECK_OVERDUE to listOf("A2", "A1"),
                )
        }

        test("items without a date are sorted by tag, and an item can need two things") {
            listOf(
                row("A10", DerivedStatus.MISSING_DATA, isMissingData = true),
                row("A9", DerivedStatus.DO_NOT_USE, isMissingData = true),
            ).tags() shouldBe
                listOf(
                    DerivedStatus.DO_NOT_USE to listOf("A9"),
                    DerivedStatus.MISSING_DATA to listOf("A9", "A10"),
                )
        }

        test("the next check is the earliest one") {
            val state =
                DashboardState(
                    listOf(
                        row("A1", DerivedStatus.OK),
                        row("A2", DerivedStatus.OK, nextCheck = 90),
                        row("A3", DerivedStatus.OK, nextCheck = 60),
                    ),
                    sync = SyncState(),
                )
            state.nextCheck?.item?.tagId shouldBe "A3"
            state.sections.shouldBeEmpty()
        }
    })
