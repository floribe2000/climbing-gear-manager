package com.floribe2000.climbinggear.client.core.sync

import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.TestDevice
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.client.testTime
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncApi
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException

class SynchronizerSpec :
    FunSpec({
        lateinit var server: FakeServer
        lateinit var phone: TestDevice

        beforeTest {
            server = FakeServer()
            phone = TestDevice(server)
        }
        afterTest { phone.close() }

        test("a new item reaches the server and another device") {
            phone.inventory.add(listOf(gearItem("i1")))
            phone.sync().shouldBeEmpty()

            phone.pending() shouldBe 0
            TestDevice(server).use { browser ->
                browser.sync()
                browser.items() shouldBe phone.items()
                browser.items().map { it.id } shouldContainExactly listOf("i1")
            }
        }

        test("marking an item as checked sends only the inspection, and shows the result at once") {
            server.put(gearItem("i1", condition = Condition.DAMAGED))
            phone.sync()

            phone.inspections.markChecked("i1", testDay, notes = " ok ")

            phone.items().single().run {
                condition shouldBe Condition.GOOD
                lastInspectionDate shouldBe testDay
            }
            phone.sync()
            server.pushed.single().map { it.entity to it.op } shouldContainExactly
                listOf(Inspection.ENTITY.name to MutationOp.CREATE)
            server.item("i1")?.lastInspectionDate shouldBe testDay
            phone.items().single() shouldBe server.item("i1")
        }

        test("removing the newest check brings the older date back") {
            phone.inventory.add(listOf(gearItem("i1")))
            phone.inspections.markChecked("i1", LocalDate(2025, 1, 1), notes = null)
            phone.inspections.markChecked("i1", testDay, notes = null)
            val newest =
                phone.inspections
                    .inspectionsOf("i1")
                    .first()
                    .first()

            phone.inspections.delete(newest.id)

            phone.items().single().lastInspectionDate shouldBe LocalDate(2025, 1, 1)
        }

        test("without a network nothing is lost and nothing is sent twice") {
            phone.inventory.add(listOf(gearItem("i1")))
            server.isOnline = false

            shouldThrow<ApiException.Unreachable> { phone.sync() }
            phone.pending() shouldBe 1
            phone.items().size shouldBe 1

            server.isOnline = true
            phone.sync()
            phone.sync()
            server.pushed.size shouldBe 1
        }

        test("only changed fields are sent, based on the version that the user saw") {
            server.put(gearItem("i1"))
            phone.sync()
            val seen = phone.items().single()

            phone.inventory.update("i1") { it.copy(brand = "Petzl") }
            phone.inventory.update("i1") { it.copy(brand = "Petzl") }
            phone.sync()

            val mutation = server.pushed.single().single()
            mutation.payload.keys shouldBe setOf("brand")
            mutation.baseUpdatedAt shouldBe seen.updatedAt
        }

        test("changes made while an earlier one is on its way build on the server's answer") {
            phone.inventory.add(listOf(gearItem("i1")))
            server.beforeAnswer = {
                server.beforeAnswer = {}
                phone.inventory.update("i1") { it.copy(notes = "typed during the push") }
            }

            phone.sync()

            val update = server.pushed.last().single()
            update.op shouldBe MutationOp.UPDATE
            update.baseUpdatedAt shouldNotBe null
            server.item("i1")?.notes shouldBe "typed during the push"
            phone.pending() shouldBe 0
        }

        test("a pull does not overwrite what the user has changed in the meantime") {
            server.put(gearItem("i1"))
            phone.sync()
            server.put(gearItem("i1").copy(brand = "Petzl", notes = "from the browser"))
            server.beforeAnswer = { path ->
                if (path == SyncApi.PULL_PATH) {
                    server.beforeAnswer = {}
                    phone.inventory.update("i1") { it.copy(notes = "typed during the pull") }
                }
            }

            phone.sync()

            phone.items().single().run {
                brand shouldBe "Petzl"
                notes shouldBe "typed during the pull"
            }
            phone.pending() shouldBe 1
        }

        test("an item deleted here does not come back with the next pull") {
            server.put(gearItem("i1"))
            phone.sync()
            phone.inventory.delete("i1")
            server.isOnline = false
            shouldThrow<ApiException.Unreachable> { phone.sync() }
            phone.items().shouldBeEmpty()

            server.isOnline = true
            server.put(gearItem("i1").copy(notes = "changed elsewhere"))
            server.beforeAnswer = { phone.items().shouldBeEmpty() }
            phone.sync()

            phone.items().shouldBeEmpty()
            server.item("i1") shouldBe null
        }

        test("an item deleted elsewhere disappears") {
            server.put(gearItem("i1"))
            phone.sync()

            server.delete(GearItem.ENTITY.name, "i1")
            phone.sync()

            phone.items().shouldBeEmpty()
        }

        test("a kit reaches another device, which can change it after a synchronisation") {
            val server = FakeServer()
            TestDevice(server).use { phone ->
                TestDevice(server).use { tablet ->
                    val rack =
                        Kit("k1", OwnerRef.user(testUser.id), "Rack", createdAt = testTime, updatedAt = testTime)
                    phone.kits.add(rack.copy(itemIds = listOf("a")))
                    phone.sync()
                    tablet.sync()

                    tablet.kits.update("k1") { it.copy(itemIds = it.itemIds + "b") }
                    tablet.sync()
                    phone.sync()
                    phone.kits.update("k1") { it.copy(itemIds = it.itemIds + "c") } shouldBe true
                    phone.sync()

                    server.kits().single().itemIds shouldBe listOf("a", "b", "c")
                    phone.kits.delete("k1")
                    phone.sync()
                    tablet.sync()
                    tablet.kits
                        .kits()
                        .first()
                        .shouldBeEmpty()
                }
            }
        }

        test("if two devices change the items of a kit at the same time, the later list wins") {
            val server = FakeServer()
            TestDevice(server).use { phone ->
                TestDevice(server).use { tablet ->
                    phone.kits.add(
                        Kit("k1", OwnerRef.user(testUser.id), "Rack", createdAt = testTime, updatedAt = testTime),
                    )
                    phone.sync()
                    tablet.sync()

                    phone.kits.update("k1") { it.copy(itemIds = listOf("a")) }
                    tablet.kits.update("k1") { it.copy(itemIds = listOf("b")) }
                    phone.sync()
                    tablet.sync()

                    server.kits().single().itemIds shouldBe listOf("b")
                }
            }
        }

        test("a refused new item is kept with its later changes, and the user is told") {
            server.refusals["i1"] = RejectionReason.INVALID_PAYLOAD
            phone.inventory.add(listOf(gearItem("i1")))
            phone.inventory.update("i1") { it.copy(notes = "later") }

            phone.sync() shouldContainExactly listOf(SyncNotice.CHANGE_REJECTED)

            phone.items().shouldBeEmpty()
            phone.pending() shouldBe 0
            phone.syncDao
                .deadLetters()
                .first()
                .map { it.op } shouldContainExactlyInAnyOrder listOf(MutationOp.CREATE, MutationOp.UPDATE)
        }

        test("a refused check is undone on the item") {
            server.put(gearItem("i1", condition = Condition.DAMAGED))
            phone.sync()
            phone.inspections.markChecked("i1", testDay, notes = null)
            val inspection =
                phone.inspections
                    .inspectionsOf("i1")
                    .first()
                    .single()
            server.refusals[inspection.id] = RejectionReason.FORBIDDEN

            phone.sync()

            phone.items().single() shouldBe server.item("i1")
        }

        test("a refused change is replaced by the server's version") {
            server.put(gearItem("i1").copy(notes = "server"))
            phone.sync()
            phone.inventory.update("i1") { it.copy(notes = "phone") }
            server.refusals["i1"] = RejectionReason.FORBIDDEN

            phone.sync()

            phone.items().single().notes shouldBe "server"
        }

        test("a change that this server does not know yet stays in the outbox and does not block others") {
            server.refusals["i1"] = RejectionReason.UNKNOWN_ENTITY
            phone.inventory.add(listOf(gearItem("i1")))
            phone.inventory.add(listOf(gearItem("i2")))

            phone.sync().shouldBeEmpty()

            phone.pending() shouldBe 1
            phone.items().map { it.id } shouldContainExactlyInAnyOrder listOf("i1", "i2")
            server.item("i2") shouldNotBe null
        }

        test("if only the pull fails, the push still counts") {
            server.put(gearItem("i1"))
            phone.sync()
            phone.inventory.update("i1") { it.copy(notes = "first") }
            server.refusals["i2"] = RejectionReason.FORBIDDEN
            phone.inventory.add(listOf(gearItem("i2")))
            server.beforeAnswer = { path -> if (path == SyncApi.PULL_PATH) throw IOException("connection lost") }

            shouldThrow<ApiException.Unreachable> { phone.sync() }
            phone.notices shouldContainExactly listOf(SyncNotice.CHANGE_REJECTED)

            server.beforeAnswer = {}
            phone.inventory.update("i1") { it.copy(notes = "second") }
            phone.sync()
            val (first, second) = server.pushed.flatten().filter { it.recordId == "i1" }
            second.baseUpdatedAt shouldNotBe first.baseUpdatedAt
        }

        test("many changes arrive in several pages") {
            server.pageSize = 2
            repeat(5) { server.put(gearItem("i$it")) }

            phone.sync()
            phone.items().size shouldBe 5
            server.pulledSince shouldContainExactly listOf(0, 2, 4)

            repeat(3) { server.put(gearItem("n$it")) }
            phone.sync()
            phone.items().size shouldBe 8
        }

        test("a resync removes what the server no longer has, except for changes of the user") {
            server.put(gearItem("i1"))
            server.put(gearItem("i2"))
            phone.sync()
            server.forget(GearItem.ENTITY, "i1")
            server.resyncOnce = true
            server.beforeAnswer = {
                server.beforeAnswer = {}
                phone.inventory.add(listOf(gearItem("new")))
            }

            phone.sync()

            phone.items().map { it.id } shouldContainExactlyInAnyOrder listOf("i2", "new")
        }

        test("another app version pulls everything again") {
            server.put(gearItem("i1"))
            phone.sync()
            phone.sync()
            phone.updateApp("1.1.0")
            phone.sync()

            server.pulledSince shouldContainExactly listOf(0, 1, 0)
        }

        test("a record that this version cannot read does not stop the others") {
            server.putRaw(GearItem.ENTITY, "broken")
            server.put(gearItem("i2"))

            phone.sync()

            phone.items().map { it.id } shouldContainExactly listOf("i2")
        }
    })
