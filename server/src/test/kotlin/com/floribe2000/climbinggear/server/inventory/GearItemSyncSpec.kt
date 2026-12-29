package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.sync.MutationStatus.APPLIED
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.server.NYLON
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

class GearItemSyncSpec :
    FunSpec({
        test("every field of an item survives") {
            withServer {
                val user = newUser()
                val item =
                    user.newItem("SEIL 1").copy(
                        category = Category.ROPE,
                        materialId = NYLON,
                        checkIntervalDaysOverride = 180,
                        maxLifetimeFromManufactureDaysOverride = 3000,
                        brand = "Edelrid",
                        model = "Größe L 🧗",
                        name = "Alpine rope",
                        attributes = mapOf("rope.lengthM" to "60", "rope.diameterMm" to "9.8"),
                        purchaseDate = LocalDate(2024, 2, 29),
                        manufactureDate = LocalDate(2023, 12, 31),
                        firstUseDate = LocalDate(2024, 3, 1),
                        condition = Condition.RETIRED,
                        notes = "Line 1\nLine 2",
                        retiredAt = LocalDate(2026, 12, 1),
                        retiredReason = "Fall",
                        createdAt = Instant.parse("2024-02-29T23:59:59.123456Z"),
                    )

                user.push(create(item)).single().result shouldBe APPLIED

                val stored = user.items().single()
                stored shouldBe item.copy(updatedAt = stored.updatedAt)
            }
        }

        test("two items may carry the same tag") {
            withServer {
                val user = newUser()
                user.push(create(user.newItem("A1")), create(user.newItem("A1"))).map { it.result } shouldContainExactly
                    listOf(APPLIED, APPLIED)
            }
        }

        test("items that break a rule or have an unknown material are rejected") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user
                    .push(
                        create(item.copy(tagId = "")),
                        create(item.copy(category = Category.UNKNOWN)),
                        create(item.copy(checkIntervalDaysOverride = 0)),
                        create(item.copy(materialId = Ids.new())),
                    ).map { it.reason }
                    .distinct() shouldContainExactly listOf(RejectionReason.INVALID_PAYLOAD)
            }
        }
    })
