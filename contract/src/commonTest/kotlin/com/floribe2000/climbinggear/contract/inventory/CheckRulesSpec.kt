package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.contract.carabiner
import com.floribe2000.climbinggear.contract.date
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.metal
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate

private data class StatusCase(
    val expected: DerivedStatus,
    val item: GearItem,
    val material: Material = metal,
)

class CheckRulesSpec :
    FunSpec({
        val today = date("2026-06-01")

        context("next check date") {
            test("is unknown without any date to count from") {
                CheckRules.nextCheckDate(carabiner, metal) shouldBe null
            }

            test("counts from the last inspection, then the first use, then the purchase") {
                val purchased = carabiner.copy(purchaseDate = date("2026-01-01"))
                val used = purchased.copy(firstUseDate = date("2026-02-01"))
                val inspected = used.copy(lastInspectionDate = date("2026-03-01"))

                CheckRules.nextCheckDate(purchased, metal) shouldBe date("2026-04-11")
                CheckRules.nextCheckDate(used, metal) shouldBe date("2026-05-12")
                CheckRules.nextCheckDate(inspected, metal) shouldBe date("2026-06-09")
            }

            test("does not exist for retired items") {
                val retired = carabiner.copy(condition = Condition.RETIRED, purchaseDate = date("2026-01-01"))

                CheckRules.nextCheckDate(retired, metal) shouldBe null
            }
        }

        context("check interval in days") {
            fun interval(
                condition: Condition,
                override: Int? = null,
                worn: Int? = null,
                regular: Int = 100,
            ): Int {
                val item =
                    carabiner.copy(
                        condition = condition,
                        checkIntervalDaysOverride = override,
                        lastInspectionDate = LocalDate(2026, 1, 1),
                    )
                val material = metal.copy(checkIntervalDays = regular, wornCheckIntervalDays = worn)
                val next = CheckRules.nextCheckDate(item, material)!!
                return (next.toEpochDays() - LocalDate(2026, 1, 1).toEpochDays()).toInt()
            }

            test("the item wins over the material") {
                interval(Condition.GOOD, override = 40) shouldBe 40
            }

            test("worn items get half the interval") {
                interval(Condition.WORN) shouldBe 50
                interval(Condition.WORN, override = 40) shouldBe 20
            }

            test("the material can set the interval for worn items") {
                interval(Condition.WORN, worn = 30) shouldBe 30
            }

            test("worn items are never checked less often than others") {
                interval(Condition.WORN, worn = 180) shouldBe 100
            }

            test("the shorter rule counts if both the item and the material have one") {
                interval(Condition.WORN, override = 30, worn = 80) shouldBe 15
                interval(Condition.WORN, override = 90, worn = 30) shouldBe 30
            }

            test("is at least one day") {
                interval(Condition.WORN, regular = 1) shouldBe 1
            }
        }

        context("retire-by date") {
            val textile = metal.copy(maxLifetimeFromManufactureDays = 1000, maxLifetimeFromFirstUseDays = 100)
            val item = carabiner.copy(manufactureDate = date("2025-01-01"), firstUseDate = date("2026-01-01"))

            test("is the earlier one of both limits") {
                CheckRules.retireByDate(item, textile) shouldBe date("2026-04-11")
                CheckRules.retireByDate(item.copy(firstUseDate = date("2027-09-01")), textile) shouldBe
                    date("2027-09-28")
            }

            test("the item wins over the material") {
                CheckRules.retireByDate(item.copy(maxLifetimeFromManufactureDaysOverride = 10), textile) shouldBe
                    date("2025-01-11")
            }

            test("does not exist for unlimited materials or missing dates") {
                CheckRules.retireByDate(item, metal) shouldBe null
                CheckRules.retireByDate(carabiner, textile) shouldBe null
            }
        }

        context("status") {
            val textile = metal.copy(maxLifetimeFromManufactureDays = 100)
            val checked = carabiner.copy(lastInspectionDate = today)
            val overdue = carabiner.copy(lastInspectionDate = date("2026-01-01"))
            // With an interval and a lifetime of 100 days, these dates put the limit on the day in the name.
            val dueYesterday = date("2026-02-20")
            val dueToday = date("2026-02-21")
            val dueIn30Days = date("2026-03-23")
            val dueIn31Days = date("2026-03-24")

            withData(
                mapOf(
                    "retired wins over everything" to
                        StatusCase(
                            DerivedStatus.RETIRED,
                            overdue.copy(condition = Condition.RETIRED, manufactureDate = dueToday),
                            textile,
                        ),
                    "damaged wins over all dates" to
                        StatusCase(
                            DerivedStatus.DO_NOT_USE,
                            overdue.copy(condition = Condition.DAMAGED, manufactureDate = dueToday),
                            textile,
                        ),
                    "end of life wins over an overdue check" to
                        StatusCase(DerivedStatus.RETIRE_DUE, overdue.copy(manufactureDate = dueToday), textile),
                    "an overdue check wins over a near end of life" to
                        StatusCase(DerivedStatus.CHECK_OVERDUE, overdue.copy(manufactureDate = dueIn30Days), textile),
                    "a near end of life wins over a check that is due soon" to
                        StatusCase(
                            DerivedStatus.RETIRE_DUE_SOON,
                            carabiner.copy(lastInspectionDate = dueToday, manufactureDate = dueIn30Days),
                            textile,
                        ),
                    "a check that is due soon wins over missing data" to
                        StatusCase(
                            DerivedStatus.CHECK_DUE_SOON,
                            carabiner.copy(lastInspectionDate = dueIn30Days),
                            textile,
                        ),
                    "a check due yesterday is overdue" to
                        StatusCase(DerivedStatus.CHECK_OVERDUE, carabiner.copy(lastInspectionDate = dueYesterday)),
                    "a check due today is not overdue yet" to
                        StatusCase(DerivedStatus.CHECK_DUE_SOON, carabiner.copy(lastInspectionDate = dueToday)),
                    "a check due after the window is fine" to
                        StatusCase(DerivedStatus.OK, carabiner.copy(lastInspectionDate = dueIn31Days)),
                    "no date for the next check" to StatusCase(DerivedStatus.MISSING_DATA, carabiner),
                    "a limited lifetime without a manufacture date" to
                        StatusCase(DerivedStatus.MISSING_DATA, checked, textile),
                    "a condition this version does not know" to
                        StatusCase(DerivedStatus.MISSING_DATA, checked.copy(condition = Condition.UNKNOWN)),
                    "checked today" to StatusCase(DerivedStatus.OK, checked),
                ),
            ) { (expected, item, material) ->
                CheckRules.status(item, material, today, dueSoonWindowDays = 30) shouldBe expected
            }
        }

        context("missing data") {
            val textile = metal.copy(maxLifetimeFromManufactureDays = 100)

            test("is reported although the status shows something more urgent") {
                val overdue = carabiner.copy(lastInspectionDate = date("2020-01-01"))

                CheckRules.status(overdue, textile, today, dueSoonWindowDays = 30) shouldBe DerivedStatus.CHECK_OVERDUE
                CheckRules.missingData(overdue, textile) shouldBe true
            }

            test("includes the first use if the lifetime counts from it") {
                val limited = metal.copy(maxLifetimeFromFirstUseDays = 100)
                val checked = carabiner.copy(lastInspectionDate = today)

                CheckRules.missingData(checked, limited) shouldBe true
                CheckRules.missingData(checked.copy(condition = Condition.NEW), limited) shouldBe false
                CheckRules.missingData(checked.copy(firstUseDate = today), limited) shouldBe false
            }

            test("does not matter for retired items") {
                CheckRules.missingData(carabiner.copy(condition = Condition.RETIRED), textile) shouldBe false
            }
        }
    })
