package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.contract.carabiner
import com.floribe2000.climbinggear.contract.date
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.metal
import com.floribe2000.climbinggear.core.Ids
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
                CheckRules.nextCheckDate(carabiner, listOf(metal)) shouldBe null
            }

            test("counts from the last inspection, then the first use, then the purchase") {
                val purchased = carabiner.copy(purchaseDate = date("2026-01-01"))
                val used = purchased.copy(firstUseDate = date("2026-02-01"))
                val inspected = used.copy(lastInspectionDate = date("2026-03-01"))

                CheckRules.nextCheckDate(purchased, listOf(metal)) shouldBe date("2026-04-11")
                CheckRules.nextCheckDate(used, listOf(metal)) shouldBe date("2026-05-12")
                CheckRules.nextCheckDate(inspected, listOf(metal)) shouldBe date("2026-06-09")
            }

            test("does not exist for retired items") {
                val retired = carabiner.copy(condition = Condition.RETIRED, purchaseDate = date("2026-01-01"))

                CheckRules.nextCheckDate(retired, listOf(metal)) shouldBe null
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
                val next = CheckRules.nextCheckDate(item, listOf(material))!!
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
            fun retireByDate(
                item: GearItem,
                material: Material,
            ) = CheckRules.firstToRetire(CheckRules.components(item, listOf(material)))?.retireBy

            val textile = metal.copy(maxLifetimeFromManufactureDays = 1000, maxLifetimeFromFirstUseDays = 100)
            val item = carabiner.copy(manufactureDate = date("2025-01-01"), firstUseDate = date("2026-01-01"))

            test("is the earlier one of both limits") {
                retireByDate(item, textile) shouldBe date("2026-04-11")
                retireByDate(item.copy(firstUseDate = date("2027-09-01")), textile) shouldBe
                    date("2027-09-28")
            }

            test("the item wins over the material") {
                retireByDate(item.copy(maxLifetimeFromManufactureDaysOverride = 10), textile) shouldBe
                    date("2025-01-11")
            }

            test("does not exist for unlimited materials or missing dates") {
                retireByDate(item, metal) shouldBe null
                retireByDate(carabiner, textile) shouldBe null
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
                CheckRules.status(item, listOf(material), today, dueSoonWindowDays = 30) shouldBe expected
            }
        }

        context("missing data") {
            val textile = metal.copy(maxLifetimeFromManufactureDays = 100)

            test("is reported although the status shows something more urgent") {
                val overdue = carabiner.copy(lastInspectionDate = date("2020-01-01"))

                CheckRules.status(overdue, listOf(textile), today, dueSoonWindowDays = 30) shouldBe
                    DerivedStatus.CHECK_OVERDUE
                CheckRules.missingData(overdue, listOf(textile)) shouldBe true
            }

            test("includes the first use if the lifetime counts from it") {
                val limited = metal.copy(maxLifetimeFromFirstUseDays = 100)
                val checked = carabiner.copy(lastInspectionDate = today)

                CheckRules.missingData(checked, listOf(limited)) shouldBe true
                CheckRules.missingData(checked.copy(condition = Condition.NEW), listOf(limited)) shouldBe false
                CheckRules.missingData(checked.copy(firstUseDate = today), listOf(limited)) shouldBe false
            }

            test("does not matter for retired items") {
                CheckRules.missingData(carabiner.copy(condition = Condition.RETIRED), listOf(textile)) shouldBe false
            }
        }

        context("parts") {
            val textile = metal.copy(id = Ids.new(), checkIntervalDays = 60, maxLifetimeFromManufactureDays = 100)
            val materials = listOf(metal, textile)
            val sling = GearPart(Ids.new(), "Sling", Category.SLING, textile.id, manufactureDate = date("2026-03-01"))
            val device = carabiner.copy(lastInspectionDate = today, parts = listOf(sling))

            fun firstToRetire(item: GearItem) = CheckRules.firstToRetire(CheckRules.components(item, materials))

            fun status(item: GearItem) = CheckRules.status(item, materials, today, dueSoonWindowDays = 30)

            test("the part that ages first decides, and is named") {
                val newerSling = sling.copy(id = Ids.new(), manufactureDate = date("2026-05-01"))

                firstToRetire(device.copy(parts = listOf(newerSling, sling))) shouldBe
                    ItemComponent(sling, textile, date("2026-06-09"), isMissingData = false)
                status(device) shouldBe DerivedStatus.RETIRE_DUE_SOON
            }

            test("the item itself still counts") {
                val old = device.copy(materialId = textile.id, manufactureDate = date("2026-02-21"))

                firstToRetire(old)?.part shouldBe null
                status(old) shouldBe DerivedStatus.RETIRE_DUE
            }

            test("a part can have a lifetime of its own") {
                firstToRetire(
                    device.copy(parts = listOf(sling.copy(maxLifetimeFromManufactureDaysOverride = 50))),
                )?.retireBy shouldBe date("2026-04-20")
            }

            test("a new sling moves the date") {
                val replaced = device.copy(parts = listOf(sling.copy(manufactureDate = today)))

                firstToRetire(replaced)?.retireBy shouldBe date("2026-09-09")
                status(replaced) shouldBe DerivedStatus.OK
            }

            test("the shortest interval of all materials counts, unless the item has its own") {
                CheckRules.nextCheckDate(device, materials) shouldBe date("2026-07-31")
                CheckRules.nextCheckDate(device.copy(checkIntervalDaysOverride = 200), materials) shouldBe
                    date("2026-12-18")
            }

            test("for worn gear, the rule for worn gear is applied to every material") {
                val worn = device.copy(condition = Condition.WORN)
                val strict = metal.copy(wornCheckIntervalDays = 10)

                CheckRules.nextCheckDate(worn, materials) shouldBe date("2026-07-01")
                CheckRules.nextCheckDate(worn, listOf(strict, textile)) shouldBe date("2026-06-11")
            }

            test("a part without a manufacture date is missing data, and the dates of the item do not replace it") {
                val undated = device.copy(manufactureDate = today, parts = listOf(sling.copy(manufactureDate = null)))

                firstToRetire(undated) shouldBe null
                CheckRules.components(undated, materials).map { it.isMissingData } shouldBe listOf(false, true)
                status(undated) shouldBe DerivedStatus.MISSING_DATA
            }

            test("an unknown material is missing data, but does not hide what follows from the others") {
                val unknown = device.copy(parts = listOf(sling, sling.copy(id = Ids.new(), materialId = Ids.new())))

                CheckRules.missingData(unknown, materials) shouldBe true
                firstToRetire(unknown)?.retireBy shouldBe date("2026-06-09")
                status(unknown) shouldBe DerivedStatus.RETIRE_DUE_SOON
                CheckRules.nextCheckDate(unknown, materials) shouldBe date("2026-07-31")
                CheckRules.status(device, emptyList(), today, dueSoonWindowDays = 30) shouldBe
                    DerivedStatus.MISSING_DATA
            }
        }
    })
