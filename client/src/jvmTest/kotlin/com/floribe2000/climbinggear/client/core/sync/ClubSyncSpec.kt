package com.floribe2000.climbinggear.client.core.sync

import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.TestDevice
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.client.testTime
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncApi
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.seconds

/** What happens on a device when its user joins and leaves clubs. */
class ClubSyncSpec :
    FunSpec({
        val club = OwnerRef.club("club")
        lateinit var server: FakeServer
        lateinit var phone: TestDevice

        beforeTest {
            server = FakeServer()
            server.put(gearItem("own"))
            server.addClub("club", name = "Alpine club")
            server.put(gearItem("shared", owner = club))
            phone = TestDevice(server)
        }
        afterTest { phone.close() }

        suspend fun ids() = phone.allItems().map { it.id }

        test("the gear of a club arrives after joining, although it is older than the last synchronisation") {
            phone.sync()
            ids() shouldContainExactly listOf("own")
            phone.clubNames().shouldBeEmpty()

            server.join("club")
            phone.sync()

            ids() shouldContainExactlyInAnyOrder listOf("own", "shared")
            phone.clubNames() shouldContainExactly listOf("Alpine club")
        }

        test("only the chosen inventory is shown, and leaving the club goes back to the own one") {
            server.put(Kit("kit", club, name = "Ropes", createdAt = testTime, updatedAt = testTime))
            server.join("club")
            phone.sync()
            phone.items().map { it.id } shouldContainExactly listOf("own")
            phone.kits
                .kits()
                .first()
                .shouldBeEmpty()

            eventually(5.seconds) {
                phone.inventories.choose("club")
                phone.inventories.chosen.value shouldBe club
            }
            phone.items().map { it.id } shouldContainExactly listOf("shared")
            phone.kits
                .kits()
                .first()
                .map { it.id } shouldContainExactly listOf("kit")

            server.leave("club")
            phone.sync()

            eventually(5.seconds) { phone.inventories.chosen.value shouldBe OwnerRef.user(testUser.id) }
            phone.items().map { it.id } shouldContainExactly listOf("own")
        }

        test("afterwards only what is new is pulled") {
            server.join("club")
            phone.sync()
            server.put(gearItem("new", owner = club))
            server.delete("item", "shared")
            server.clubsPulledSince.clear()

            phone.sync()

            ids() shouldContainExactlyInAnyOrder listOf("own", "new")
            server.clubsPulledSince.single().second shouldBe 3
        }

        test("leaving a club removes everything of it and nothing else") {
            server.addClub("other")
            server.put(gearItem("other item", owner = OwnerRef.club("other")))
            server.put(Kit("kit", club, name = "Ropes", createdAt = testTime, updatedAt = testTime))
            listOf("club", "other").forEach(server::join)
            phone.sync()
            phone.inspections.markChecked("shared", testDay, notes = null)
            phone.sync()

            server.leave("club")
            phone.sync()

            ids() shouldContainExactlyInAnyOrder listOf("own", "other item")
            phone.clubNames() shouldContainExactly listOf("other")
            phone.kits
                .allKits()
                .first()
                .shouldBeEmpty()
            phone.inspections
                .inspectionsOf("shared")
                .first()
                .shouldBeEmpty()
        }

        test("changes that were not sent before leaving are refused and removed") {
            server.join("club")
            phone.sync()
            phone.inventory.update("shared") { it.copy(brand = "Petzl") }
            phone.inventory.add(listOf(gearItem("new", owner = club)))
            phone.inspections.markChecked("shared", testDay, notes = null)
            server.leave("club")

            phone.sync() shouldContainExactly listOf(SyncNotice.CHANGE_REJECTED)

            ids() shouldContainExactly listOf("own")
            phone.pending() shouldBe 0
            phone.syncDao
                .deadLetters()
                .first()
                .size shouldBe 3
        }

        test("a change made while the club disappears is refused the next time") {
            server.join("club")
            phone.sync()
            server.leave("club")
            server.beforeAnswer = {
                server.beforeAnswer = {}
                phone.inventory.update("shared") { it.copy(brand = "Petzl") }
            }

            phone.sync()
            phone.pending() shouldBe 1
            phone.sync()

            phone.pending() shouldBe 0
            ids() shouldContainExactly listOf("own")
        }

        test("joining again brings everything back") {
            server.join("club")
            phone.sync()
            server.leave("club")
            phone.sync()

            server.join("club")
            phone.sync()

            ids() shouldContainExactlyInAnyOrder listOf("own", "shared")
        }

        test("a club is offered when everything of it has arrived, and stays while it is pulled again") {
            server.put(gearItem("later", owner = club))
            server.join("club")
            server.pageSize = 1
            val offered = mutableListOf<List<String>>()
            server.beforeAnswer = { if (server.clubsPulledSince.isNotEmpty()) offered += phone.clubNames() }

            phone.sync()
            offered.distinct() shouldContainExactly listOf(emptyList())
            phone.clubNames() shouldContainExactly listOf("Alpine club")

            offered.clear()
            phone.updateApp("2.0.0")
            phone.sync()
            offered.distinct() shouldContainExactly listOf(listOf("Alpine club"))
        }

        test("records of an interrupted first pull are removed after leaving") {
            server.put(gearItem("later", owner = club))
            server.join("club")
            server.pageSize = 1
            // The second page is the last one that arrives.
            server.beforeAnswer = { if (server.clubsPulledSince.size == 2) server.isOnline = false }
            shouldThrow<ApiException.Unreachable> { phone.sync() }
            ids() shouldContainExactlyInAnyOrder listOf("own", "shared")

            server.beforeAnswer = {}
            server.isOnline = true
            server.leave("club")
            phone.sync()

            ids() shouldContainExactly listOf("own")
        }

        test("a club that cannot be pulled is reported, but does not keep the others from arriving") {
            val problems = listOf(HttpStatusCode.Forbidden, HttpStatusCode.NotFound, HttpStatusCode.InternalServerError)
            problems.forEachIndexed { index, status ->
                server.addClub("c$index")
                server.put(gearItem("item of c$index", owner = OwnerRef.club("c$index")))
                server.join("c$index")
                server.clubProblems["c$index"] = status
            }
            server.join("club")

            shouldThrow<ApiException.Failed> { phone.sync() }

            ids() shouldContainExactlyInAnyOrder listOf("own", "shared")
            phone.syncDao
                .state()
                ?.syncedAt
                .shouldBeNull()

            server.clubProblems.clear()
            phone.sync()
            ids() shouldContainExactlyInAnyOrder listOf("own", "shared", "item of c0", "item of c1", "item of c2")
        }

        test("being removed from a club during a synchronisation is not a failure") {
            server.join("club")
            phone.sync()
            server.beforeAnswer = { path ->
                if (path == SyncApi.PULL_PATH) {
                    server.beforeAnswer = {}
                    server.leave("club")
                }
            }

            phone.sync()

            ids() shouldContainExactly listOf("own")
            phone.clubNames().shouldBeEmpty()
        }

        test("a club is also removed if the server has forgotten that the user belonged to it") {
            server.join("club")
            phone.sync()
            server.forget(ClubMembership.ENTITY, "in-club")
            server.resyncOnce = true

            phone.sync()

            ids() shouldContainExactly listOf("own")
        }

        test("a refused change and an app update pull the clubs again from the beginning") {
            server.join("club")
            phone.sync()
            server.refusals["shared"] = RejectionReason.INVALID_PAYLOAD
            phone.inventory.update("shared") { it.copy(brand = "Petzl") }
            phone.sync()
            server.clubsPulledSince.last().second shouldBe SyncApi.INITIAL_CURSOR
            phone
                .allItems()
                .single { it.owner == club }
                .brand
                .shouldBeNull()

            phone.sync()
            server.clubsPulledSince.last().second shouldBe 3
            phone.updateApp("2.0.0")
            phone.sync()
            server.clubsPulledSince.last().second shouldBe SyncApi.INITIAL_CURSOR
        }
    })
