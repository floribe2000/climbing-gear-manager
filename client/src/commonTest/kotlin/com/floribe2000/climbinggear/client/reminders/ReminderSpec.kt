package com.floribe2000.climbinggear.client.reminders

import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus
import kotlin.time.Instant

class ReminderSpec :
    FunSpec({
        fun day(offset: Int) = testDay.plus(offset, DateTimeUnit.DAY)

        fun row(
            status: DerivedStatus,
            nextCheck: Int? = null,
            retireBy: Int? = null,
        ) = ItemWithStatus(
            item = gearItem("i1"),
            material = null,
            status = status,
            nextCheck = nextCheck?.let(::day),
            retireBy = retireBy?.let(::day),
            isMissingData = false,
        )

        test("only dates that come close or have passed lead to a reminder") {
            DerivedStatus.entries.associateWith { row(it, nextCheck = 1, retireBy = 2).toReminder()?.date } shouldBe
                mapOf(
                    DerivedStatus.OK to null,
                    DerivedStatus.CHECK_DUE_SOON to day(1),
                    DerivedStatus.CHECK_OVERDUE to day(1),
                    DerivedStatus.RETIRE_DUE_SOON to day(2),
                    DerivedStatus.RETIRE_DUE to day(2),
                    DerivedStatus.DO_NOT_USE to null,
                    DerivedStatus.RETIRED to null,
                    DerivedStatus.MISSING_DATA to null,
                )
        }

        test("the same state is remembered, also while something more urgent hides it") {
            val told = setOf(row(DerivedStatus.RETIRE_DUE_SOON, nextCheck = 5, retireBy = 20).toReminder()!!)
            told.stillValid(listOf(row(DerivedStatus.CHECK_OVERDUE, nextCheck = -1, retireBy = 20))) shouldBe told
        }

        test("a reminder is forgotten after a check and together with its item") {
            val told = setOf(row(DerivedStatus.CHECK_DUE_SOON, nextCheck = 5).toReminder()!!)
            told.stillValid(listOf(row(DerivedStatus.OK, nextCheck = 365))).shouldBeEmpty()
            told.stillValid(emptyList()).shouldBeEmpty()
        }

        test("the next run is at 9 in the morning, also when the clocks change") {
            val zone = TimeZoneContext.System.get("Europe/Berlin")

            fun next(now: String) = nextReminderTime(Instant.parse(now), zone).toString()
            next("2026-06-15T05:00:00Z") shouldBe "2026-06-15T07:00:00Z"
            next("2026-06-15T07:00:00Z") shouldBe "2026-06-16T07:00:00Z"
            next("2026-06-15T21:59:00Z") shouldBe "2026-06-16T07:00:00Z"
            next("2026-10-24T07:00:05Z") shouldBe "2026-10-25T08:00:00Z"
        }
    })
