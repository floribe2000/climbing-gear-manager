package com.floribe2000.climbinggear.server.inspections

import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.sync.MutationStatus.APPLIED
import com.floribe2000.climbinggear.core.sync.MutationStatus.OVERWROTE_NEWER
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.delete
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonPrimitive

class InspectionSyncSpec :
    FunSpec({
        val worn = "condition" to JsonPrimitive(Condition.WORN.name)

        test("marking an item as checked sets its last inspection date") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user.push(create(item))
                val cursor = user.pull().next
                val inspection =
                    user.newInspection(item.id).copy(
                        notes = "fine",
                        answers = listOf(InspectionAnswer(Ids.new(), "Any cracks?", valueBool = false)),
                    )

                user.push(create(inspection)).single().result shouldBe APPLIED

                val stored = user.inspections().single()
                stored shouldBe inspection.copy(updatedAt = stored.updatedAt)
                user.items().single().lastInspectionDate shouldBe inspection.inspectedAt
                // The app has to hear about the changed item, too.
                user
                    .pull(since = cursor)
                    .changes
                    .map { it.entity }
                    .toSet() shouldBe setOf("item", "inspection")
            }
        }

        test("the newest inspection counts, also after changes and deletions") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                val newest = user.newInspection(item.id, LocalDate(2026, 12, 1))
                val older = user.newInspection(item.id, LocalDate(2025, 12, 1))

                suspend fun lastInspection() = user.items().single().lastInspectionDate

                user.push(create(item), create(newest), create(older))
                lastInspection() shouldBe LocalDate(2026, 12, 1)
                user.push(update(Inspection.ENTITY, newest.id, null, "inspectedAt" to JsonPrimitive("2026-11-01")))
                lastInspection() shouldBe LocalDate(2026, 11, 1)
                user.push(delete(Inspection.ENTITY, newest.id))
                lastInspection() shouldBe LocalDate(2025, 12, 1)
                user.push(delete(Inspection.ENTITY, older.id))
                lastInspection() shouldBe null
            }
        }

        test("moving an inspection to another item corrects both") {
            withServer {
                val user = newUser()
                val (wrong, right) = user.newItem("A1") to user.newItem("A2")
                val inspection = user.newInspection(wrong.id)
                user.push(create(wrong), create(right), create(inspection))

                user.push(update(Inspection.ENTITY, inspection.id, null, "itemId" to JsonPrimitive(right.id)))

                user.items().associate { it.tagId to it.lastInspectionDate } shouldBe
                    mapOf("A1" to null, "A2" to inspection.inspectedAt)
            }
        }

        test("checking an item and changing its condition in one go is no conflict") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user.push(create(item))
                val base = user.items().single().updatedAt

                user
                    .push(create(user.newInspection(item.id)), update(GearItem.ENTITY, item.id, base, worn))
                    .map { it.result } shouldContainExactly listOf(APPLIED, APPLIED)
            }
        }

        test("a conflict is not hidden by the inspection that comes with the change") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user.push(create(item))
                val base = user.items().single().updatedAt
                user.push(update(GearItem.ENTITY, item.id, base, "brand" to JsonPrimitive("Petzl")))

                user
                    .push(create(user.newInspection(item.id)), update(GearItem.ENTITY, item.id, base, worn))
                    .map { it.result } shouldContainExactly listOf(APPLIED, OVERWROTE_NEWER)
            }
        }

        test("an inspection of a deleted item is kept") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user.push(create(item), delete(GearItem.ENTITY, item.id))

                user.push(create(user.newInspection(item.id))).single().result shouldBe APPLIED
                user.items().shouldBeEmpty()
            }
        }

        test("inspections that break a rule are rejected") {
            withServer {
                val (user, other) = newUser() to newUser()
                val (item, foreignItem) = user.newItem() to other.newItem()
                user.push(create(item))
                other.push(create(foreignItem))
                val valid = user.newInspection(item.id)

                user
                    .push(
                        create(valid.copy(itemId = Ids.new())),
                        create(valid.copy(itemId = foreignItem.id)),
                        create(valid.copy(itemId = "A1")),
                        create(valid.copy(inspectorId = other.userId)),
                        create(valid.copy(sessionId = "1")),
                        create(valid.copy(outcome = InspectionOutcome.UNKNOWN)),
                        create(valid.copy(resultingCondition = Condition.UNKNOWN)),
                        create(valid.copy(notes = "x".repeat(10_001))),
                    ).map { it.reason }
                    .distinct() shouldContainExactly listOf(RejectionReason.INVALID_PAYLOAD)

                user.inspections().shouldBeEmpty()
                other.items().single().lastInspectionDate shouldBe null
            }
        }
    })
