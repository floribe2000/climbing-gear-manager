package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.sync.MutationStatus.APPLIED
import com.floribe2000.climbinggear.core.sync.MutationStatus.REJECTED
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.delete
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

class KitSyncSpec :
    FunSpec({
        fun ids(vararg itemIds: String) = "itemIds" to JsonArray(itemIds.map(::JsonPrimitive))

        test("every field of a kit survives, and the items keep their order") {
            withServer {
                val user = newUser()
                val (first, second) = user.newItem("A1") to user.newItem("A2")
                val kit = user.newKit(second.id, first.id).copy(description = "Größe L\nWinter", sortOrder = 3)

                user.push(create(first), create(second), create(kit)).map { it.result }.distinct() shouldBe
                    listOf(APPLIED)

                val stored = user.kits().single()
                stored shouldBe kit.copy(updatedAt = stored.updatedAt)
            }
        }

        test("a kit survives if one of its items was refused") {
            withServer {
                val user = newUser()
                val (good, refused) = user.newItem("A1") to user.newItem("A2").copy(category = Category.UNKNOWN)

                user
                    .push(
                        create(good),
                        create(refused),
                        create(user.newKit(good.id, refused.id)),
                    ).map { it.result } shouldBe
                    listOf(APPLIED, REJECTED, APPLIED)

                user.kits().single().itemIds shouldBe listOf(good.id, refused.id)
            }
        }

        test("a kit contains no items of others") {
            withServer {
                val (user, other) = newUser() to newUser()
                val foreign = other.newItem()
                other.push(create(foreign))
                val kit = user.newKit()

                user.push(create(user.newKit(foreign.id))).single().reason shouldBe RejectionReason.INVALID_PAYLOAD
                user.push(create(kit), update(Kit.ENTITY, kit.id, null, ids(foreign.id))).map { it.reason } shouldBe
                    listOf(null, RejectionReason.INVALID_PAYLOAD)
                user
                    .kits()
                    .single()
                    .itemIds
                    .shouldBeEmpty()
                other.kits().shouldBeEmpty()
            }
        }

        test("a deleted item can stay in a kit that is changed") {
            withServer {
                val user = newUser()
                val (first, second) = user.newItem("A1") to user.newItem("A2")
                val kit = user.newKit(first.id)
                user.push(create(first), create(kit), delete(GearItem.ENTITY, first.id), create(second))

                user.push(update(Kit.ENTITY, kit.id, null, ids(first.id, second.id))).single().result shouldBe APPLIED

                user.kits().single().itemIds shouldBe listOf(first.id, second.id)
            }
        }

        test("a kit without a name is rejected") {
            withServer {
                val user = newUser()
                user.push(create(user.newKit().copy(name = " "))).single().reason shouldBe
                    RejectionReason.INVALID_PAYLOAD
            }
        }
    })
