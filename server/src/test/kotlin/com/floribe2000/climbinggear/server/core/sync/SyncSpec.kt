package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.ApiError
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationStatus.ALREADY_APPLIED
import com.floribe2000.climbinggear.core.sync.MutationStatus.APPLIED
import com.floribe2000.climbinggear.core.sync.MutationStatus.OVERWROTE_NEWER
import com.floribe2000.climbinggear.core.sync.MutationStatus.REJECTED
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.server.ALUMINIUM
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.delete
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class SyncSpec :
    FunSpec({
        val brand = "brand" to JsonPrimitive("Petzl")
        val model = "model" to JsonPrimitive("Spirit")

        test("a created record comes back in the next pull, with the time of the server") {
            withServer {
                val user = newUser()
                val item = user.newItem()

                val answer = user.push(create(item)).single()

                answer.result shouldBe APPLIED
                val stored = user.items().single()
                stored.updatedAt shouldBe answer.updatedAt
                stored shouldBe item.copy(updatedAt = stored.updatedAt)
                (stored.updatedAt > item.updatedAt) shouldBe true
            }
        }

        test("an update changes only the fields it contains, and null clears a field") {
            withServer {
                val user = newUser()
                val item = user.newItem().copy(notes = "bought used", name = "old")
                user.push(create(item))
                val base = user.items().single().updatedAt

                user
                    .push(update(GearItem.ENTITY, item.id, base, brand, "name" to JsonNull))
                    .single()
                    .result shouldBe APPLIED

                val stored = user.items().single()
                stored shouldBe item.copy(brand = "Petzl", name = null, updatedAt = stored.updatedAt)
            }
        }

        test("fields that only the server may set are ignored") {
            withServer {
                val (user, victim) = newUser() to newUser()
                val item = user.newItem()
                val forged =
                    mapOf(
                        "updatedAt" to JsonPrimitive("2000-01-01T00:00:00Z"),
                        "deletedAt" to JsonPrimitive("2000-01-01T00:00:00Z"),
                        "lastInspectionDate" to JsonPrimitive("2000-01-01"),
                    )
                val creation = create(item)
                user.push(creation.copy(payload = JsonObject(creation.payload + forged)))
                user.items().single().run { this shouldBe item.copy(updatedAt = updatedAt) }

                user.push(
                    update(
                        GearItem.ENTITY,
                        item.id,
                        null,
                        "id" to JsonPrimitive(Ids.new()),
                        "createdAt" to JsonPrimitive("2000-01-01T00:00:00Z"),
                        "owner" to
                            JsonObject(mapOf("type" to JsonPrimitive("USER"), "id" to JsonPrimitive(victim.userId))),
                        *forged.toList().toTypedArray(),
                    ),
                )

                val stored = user.items().single()
                stored shouldBe item.copy(updatedAt = stored.updatedAt)
            }
        }

        test("a repeated mutation is recognised and changes nothing") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                val mutations = arrayOf(create(item), update(GearItem.ENTITY, item.id, null, brand))
                user.push(*mutations)
                val before = user.pull()

                val answers = user.push(*mutations)

                answers.map { it.result } shouldContainExactly listOf(ALREADY_APPLIED, ALREADY_APPLIED)
                answers.map { it.updatedAt }.distinct() shouldContainExactly listOf(user.items().single().updatedAt)
                user.pull() shouldBe before
            }
        }

        test("a rejected mutation can be repeated and gives the reason again") {
            withServer {
                val user = newUser()
                val mutation = update(GearItem.ENTITY, Ids.new(), null, brand)
                repeat(2) { user.push(mutation).single().reason shouldBe RejectionReason.NOT_FOUND }
            }
        }

        test("a mutation id used by somebody else does not get in the way") {
            withServer {
                val (first, second) = newUser() to newUser()
                val mutation = create(first.newItem())
                first.push(mutation)

                second.push(create(second.newItem()).copy(mutationId = mutation.mutationId)).single().result shouldBe
                    APPLIED
            }
        }

        test("an edit based on old data is applied, but reported") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user.push(create(item))
                val base = user.items().single().updatedAt
                user.push(update(GearItem.ENTITY, item.id, base, brand)).single().result shouldBe APPLIED

                user.push(update(GearItem.ENTITY, item.id, base, model)).single().result shouldBe OVERWROTE_NEWER

                val stored = user.items().single()
                stored.brand shouldBe "Petzl"
                stored.model shouldBe "Spirit"
            }
        }

        test("several offline edits of one record are no conflict with each other") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user.push(create(item))
                val base = user.items().single().updatedAt
                val first = update(GearItem.ENTITY, item.id, base, brand)
                val second = update(GearItem.ENTITY, item.id, base, model)
                val third = update(GearItem.ENTITY, item.id, base, "name" to JsonPrimitive("x"))

                user.push(first, second).map { it.result } shouldContainExactly listOf(APPLIED, APPLIED)
                // The answer got lost and the user made another change before the client tried again.
                user.push(first, second, third).map { it.result } shouldContainExactly
                    listOf(ALREADY_APPLIED, ALREADY_APPLIED, APPLIED)
            }
        }

        test("a deleted record becomes a tombstone") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                user.push(create(item))
                val cursor = user.pull().next

                user.push(delete(GearItem.ENTITY, item.id)).single().result shouldBe APPLIED

                val change = user.pull(since = cursor).changes.single()
                change.record shouldBe null
                change.tombstone.shouldNotBeNull().id shouldBe item.id
                user.push(delete(GearItem.ENTITY, item.id)).single().result shouldBe APPLIED
                user.push(update(GearItem.ENTITY, item.id, null, brand)).single().run {
                    reason shouldBe RejectionReason.NOT_FOUND
                    current?.tombstone?.id shouldBe item.id
                }
                user.push(create(item)).single().reason shouldBe RejectionReason.ALREADY_EXISTS
            }
        }

        test("one rejected mutation does not stop the others, and the client learns what the server has") {
            withServer {
                val user = newUser()
                val item = user.newItem("A1")
                val invalid = update(GearItem.ENTITY, item.id, null, "tagId" to JsonPrimitive(" a1 "))

                val results = user.push(create(item), invalid, create(user.newItem("A2")))

                results.map { it.result } shouldContainExactly listOf(APPLIED, REJECTED, APPLIED)
                results[1].reason shouldBe RejectionReason.INVALID_PAYLOAD
                results[1].current shouldBe
                    user.pull().changes.single { it.record?.get("tagId") == JsonPrimitive("A1") }
                user.items().map { it.tagId } shouldContainExactly listOf("A1", "A2")
            }
        }

        test("nobody sees or changes records of somebody else") {
            withServer {
                val (owner, stranger) = newUser() to newUser(roles = listOf("gear-admin"))
                val item = owner.newItem()
                owner.push(create(item))

                stranger.items().shouldBeEmpty()
                val attempts =
                    stranger.push(
                        update(GearItem.ENTITY, item.id, null, brand),
                        delete(GearItem.ENTITY, item.id),
                        create(item.copy(owner = stranger.owner)),
                    )
                attempts.map { it.reason } shouldContainExactly
                    listOf(RejectionReason.FORBIDDEN, RejectionReason.FORBIDDEN, RejectionReason.ALREADY_EXISTS)
                attempts.map { it.current } shouldContainExactly listOf(null, null, null)
                owner.items().single().brand shouldBe null
            }
        }

        test("a forged owner is rejected") {
            withServer {
                val (user, victim) = newUser() to newUser()

                user
                    .push(
                        create(user.newItem().copy(owner = victim.owner)),
                        create(user.newItem().copy(owner = OwnerRef.user("nobody"))),
                    ).map { it.reason }
                    .distinct() shouldContainExactly listOf(RejectionReason.FORBIDDEN)

                victim.items().shouldBeEmpty()
            }
        }

        test("materials are readable for everybody and cannot be changed") {
            withServer {
                val admin = newUser(roles = listOf("gear-admin"))

                val result = admin.push(update(Material.ENTITY, ALUMINIUM, null, "name" to JsonPrimitive("x"))).single()

                result.reason shouldBe RejectionReason.FORBIDDEN
                result.current?.record?.get("name") shouldBe JsonPrimitive("Aluminium")
            }
        }

        test("mutations the server cannot make sense of are rejected one by one") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                val valid = create(item)

                user
                    .push(
                        valid.copy(entity = "spaceship"),
                        valid.copy(mutationId = "1"),
                        valid.copy(recordId = Ids.new()),
                        Mutation(Ids.new(), "item", MutationOp.CREATE, Ids.new()),
                    ).map { it.reason } shouldContainExactly
                    listOf(RejectionReason.UNKNOWN_ENTITY) + List(3) { RejectionReason.INVALID_PAYLOAD }
                user.items().shouldBeEmpty()
            }
        }

        test("values that Postgres cannot store are rejected instead of failing the whole push") {
            withServer {
                val user = newUser()
                val item = user.newItem()

                val mutations =
                    listOf(
                        "notes" to JsonPrimitive("a\u0000b"),
                        "purchaseDate" to JsonPrimitive("+999999-01-01"),
                        "purchaseDate" to JsonPrimitive("-0044-03-15"),
                    ).map { update(GearItem.ENTITY, item.id, null, it) }

                user.push(create(item), *mutations.toTypedArray()).map { it.reason } shouldContainExactly
                    listOf(null) + List(mutations.size) { RejectionReason.INVALID_PAYLOAD }
            }
        }

        test("a pull is split into pages without losing anything") {
            withServer {
                val user = newUser()
                val items = List(7) { user.newItem("A$it") }
                user.push(*items.map(::create).toTypedArray())
                val everything = user.pull().changes

                val pages =
                    generateSequenceSuspending(user.pull(limit = 5)) { if (it.hasMore) user.pull(it.next, 5) else null }

                pages.flatMap { it.changes } shouldBe everything
                pages.dropLast(1).forEach { it.changes shouldHaveSize 5 }
                user.pull(since = pages.last().next).run {
                    changes.shouldBeEmpty()
                    next shouldBe pages.last().next
                    hasMore shouldBe false
                }
            }
        }

        test("devices that write at the same time do not hide records from a client that pulls") {
            withServer {
                val user = newUser()
                val seen = mutableSetOf<String>()
                var cursor = user.pull().next

                suspend fun pullOnce() {
                    val page = user.pull(since = cursor)
                    page.changes.forEach {
                        seen +=
                            it.record
                                .shouldNotBeNull()
                                .getValue("tagId")
                                .toString()
                    }
                    cursor = page.next
                }
                coroutineScope {
                    val writers = List(5) { w -> async { repeat(5) { user.push(create(user.newItem("W$w-$it"))) } } }
                    val reader = async { while (writers.any { it.isActive }) pullOnce() }
                    writers.awaitAll()
                    reader.await()
                }
                pullOnce()

                seen shouldHaveSize 25
            }
        }

        test("a record that is far too large is rejected") {
            withServer {
                val user = newUser()
                val item = user.newItem()
                val answers =
                    List(
                        InspectionRules.MAX_ANSWERS,
                    ) { InspectionAnswer(Ids.new(), "x".repeat(InspectionRules.MAX_ANSWER_LENGTH)) }

                user
                    .push(
                        create(item),
                        create(user.newInspection(item.id).copy(answers = answers)),
                    ).last()
                    .reason shouldBe
                    RejectionReason.INVALID_PAYLOAD
            }
        }

        test("a cursor from the future makes the client start over") {
            withServer {
                val response = newUser().pull(since = Long.MAX_VALUE)
                response.resync shouldBe true
                response.next shouldBe SyncApi.INITIAL_CURSOR
            }
        }

        test("requests that are not a push or a pull are answered with 400") {
            withServer {
                val token = TestIssuer.token(Ids.new())
                for (body in listOf("", "{", "[]", """{"mutations":[{"op":"EXPLODE"}]}""")) {
                    val response =
                        client.post(SyncApi.PUSH_PATH) {
                            bearerAuth(token)
                            contentType(ContentType.Application.Json)
                            setBody(body)
                        }
                    response.status shouldBe HttpStatusCode.BadRequest
                    GearJson.decodeFromString<ApiError>(response.bodyAsText()).code shouldBe "bad_request"
                }
                for (query in listOf("since=x", "since=-1", "limit=0", "limit=many")) {
                    client.get("${SyncApi.PULL_PATH}?$query") { bearerAuth(token) }.status shouldBe
                        HttpStatusCode.BadRequest
                }
            }
        }
    })

private suspend fun <T : Any> generateSequenceSuspending(
    first: T,
    next: suspend (T) -> T?,
): List<T> =
    buildList {
        var current: T? = first
        while (current != null) {
            add(current)
            current = next(current)
        }
    }
