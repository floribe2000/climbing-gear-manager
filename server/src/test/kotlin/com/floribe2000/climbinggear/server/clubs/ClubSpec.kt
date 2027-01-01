package com.floribe2000.climbinggear.server.clubs

import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.UserList
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubChange
import com.floribe2000.climbinggear.contract.clubs.ClubDetails
import com.floribe2000.climbinggear.contract.clubs.ClubList
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.contract.clubs.ClubsApi
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.RecordPatch
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.server.TestUser
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.delete
import com.floribe2000.climbinggear.server.newAdmin
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonPrimitive

class ClubSpec :
    FunSpec({
        val brand = "brand" to JsonPrimitive("Petzl")

        suspend fun TestUser.memberships() = pull().changes.records(ClubMembership.ENTITY, ClubMembership.serializer())

        fun TestUser.clubItem(
            club: String,
            tagId: String = "C1",
        ) = newItem(tagId).copy(owner = OwnerRef.club(club))

        test("members share the gear of their club, including checks") {
            withServer {
                val (anna, ben) = newUser() to newUser()
                val club = Ids.new()
                newAdmin().saveClub(club, "Climbers", anna, ben).status shouldBe HttpStatusCode.OK
                val item = anna.clubItem(club)
                val check = ben.newInspection(item.id, LocalDate(2026, 12, 20)).copy(owner = item.owner)

                anna.push(create(item)).single().result shouldBe MutationStatus.APPLIED
                ben.push(create(check)).single().result shouldBe MutationStatus.APPLIED
                ben.push(update(GearItem.ENTITY, item.id, null, brand)).single().result shouldBe MutationStatus.APPLIED

                val stored = anna.items(club).single()
                stored.brand shouldBe "Petzl"
                stored.lastInspectionDate shouldBe LocalDate(2026, 12, 20)
                val checks =
                    anna.pull(club = club).changes.records(Inspection.ENTITY, Inspection.serializer())
                checks.map { it.inspectorId } shouldContainExactly listOf(ben.userId)
            }
        }

        test("members delete the gear and the checks of others, but do not rewrite their checks") {
            withServer {
                val (anna, ben) = newUser() to newUser()
                val club = Ids.new()
                newAdmin().saveClub(club, "Climbers", anna, ben)
                val item = anna.clubItem(club)
                val check = ben.newInspection(item.id).copy(owner = item.owner)
                ben.push(create(item), create(check))
                val rewriting = update(Inspection.ENTITY, check.id, null, "notes" to JsonPrimitive("fine"))

                anna.push(rewriting).single().reason shouldBe RejectionReason.INVALID_PAYLOAD
                ben.push(rewriting).single().result shouldBe MutationStatus.APPLIED
                anna
                    .push(delete(Inspection.ENTITY, check.id), delete(GearItem.ENTITY, item.id))
                    .map { it.result }
                    .distinct() shouldContainExactly listOf(MutationStatus.APPLIED)
                ben.items(club).shouldBeEmpty()
            }
        }

        test("the pull that older apps know contains nothing of the club") {
            withServer {
                val anna = newUser()
                val club = Ids.new()
                newAdmin().saveClub(club, "Climbers", anna)
                val own = anna.newItem("A1")
                val shared = anna.clubItem(club)
                anna.push(create(own), create(shared), create(anna.newInspection(shared.id).copy(owner = shared.owner)))

                val personal = anna.pull().changes

                personal.records(GearItem.ENTITY, GearItem.serializer()).map { it.id } shouldContainExactly
                    listOf(own.id)
                personal.map { it.entity }.toSet() shouldBe
                    setOf(
                        Material.ENTITY,
                        ChecklistQuestion.ENTITY,
                        UserSettings.ENTITY,
                        GearItem.ENTITY,
                        ClubMembership.ENTITY,
                    ).map { it.name }.toSet()
                anna
                    .pull(club = club)
                    .changes
                    .map { it.entity }
                    .toSet() shouldBe
                    setOf(Club.ENTITY.name, GearItem.ENTITY.name, Inspection.ENTITY.name)
            }
        }

        test("somebody who is not a member has no access, not even an admin") {
            withServer {
                val (anna, stranger, admin) = Triple(newUser(), newUser(), newAdmin())
                val (club, otherClub) = Ids.new() to Ids.new()
                admin.saveClub(club, "Climbers", anna)
                admin.saveClub(otherClub, "Others", stranger)
                val item = anna.clubItem(club)
                anna.push(create(item))

                listOf(stranger, admin).forEach { user ->
                    user.get(SyncApi.clubPullPath(club)).status shouldBe HttpStatusCode.Forbidden
                    val answers =
                        user.push(
                            create(user.clubItem(club)),
                            create(user.newInspection(item.id)),
                            create(user.newInspection(item.id).copy(owner = item.owner)),
                            update(GearItem.ENTITY, item.id, null, brand),
                            delete(GearItem.ENTITY, item.id),
                        )
                    answers.map { it.result }.distinct() shouldContainExactly listOf(MutationStatus.REJECTED)
                    answers.map { it.current }.distinct() shouldContainExactly listOf(null)
                }
                anna.items(club).single().brand shouldBe null
                stranger.get(SyncApi.clubPullPath("nonsense")).status shouldBe HttpStatusCode.Forbidden
            }
        }

        test("a kit of a club contains only gear of that club") {
            withServer {
                val anna = newUser()
                val club = Ids.new()
                newAdmin().saveClub(club, "Climbers", anna)
                val (own, shared) = anna.newItem("A1") to anna.clubItem(club)
                anna.push(create(own), create(shared))
                val kit = anna.newKit(shared.id).copy(owner = shared.owner)

                anna.push(create(kit)).single().result shouldBe MutationStatus.APPLIED
                anna
                    .push(create(anna.newKit(own.id).copy(owner = shared.owner)), create(anna.newKit(shared.id)))
                    .map { it.reason } shouldContainExactly
                    listOf(RejectionReason.INVALID_PAYLOAD, RejectionReason.INVALID_PAYLOAD)
            }
        }

        test("an item cannot be moved between inventories") {
            withServer {
                val anna = newUser()
                val club = Ids.new()
                newAdmin().saveClub(club, "Climbers", anna)
                val item = anna.newItem()
                val clubOwner = GearJson.encodeToJsonElement(OwnerRef.serializer(), OwnerRef.club(club))

                anna.push(create(item), update(GearItem.ENTITY, item.id, null, "owner" to clubOwner))

                anna.items().single().owner shouldBe anna.owner
                anna.items(club).shouldBeEmpty()
            }
        }

        test("a member who leaves gets a tombstone and loses access at once") {
            withServer {
                val (anna, ben, admin) = Triple(newUser(), newUser(), newAdmin())
                val club = Ids.new()
                admin.saveClub(club, "Climbers", anna, ben)
                val item = anna.clubItem(club)
                anna.push(create(item))
                val before = anna.pull()
                val membership = anna.memberships().single()

                admin.saveClub(club, "Climbers", ben)

                val change = anna.pull(since = before.next).changes.single()
                change.entity shouldBe ClubMembership.ENTITY.name
                change.tombstone.shouldNotBeNull().id shouldBe membership.id
                anna.get(SyncApi.clubPullPath(club)).status shouldBe HttpStatusCode.Forbidden
                anna
                    .push(update(GearItem.ENTITY, item.id, null, brand), create(anna.clubItem(club, "C2")))
                    .map { it.reason to it.current }
                    .distinct() shouldContainExactly listOf(RejectionReason.FORBIDDEN to null)
                ben.items(club).single().brand shouldBe null
            }
        }

        test("a member who comes back gets a new membership and sees what is there") {
            withServer {
                val (anna, ben, admin) = Triple(newUser(), newUser(), newAdmin())
                val club = Ids.new()
                admin.saveClub(club, "Climbers", anna, ben)
                val first = anna.memberships().single()
                admin.saveClub(club, "Climbers", ben)
                ben.push(create(ben.clubItem(club)))
                admin.saveClub(club, "Climbers", anna, ben)

                val second = anna.memberships().single()

                second.id shouldNotBe first.id
                second.clubId shouldBe club
                anna.items(club).map { it.tagId } shouldContainExactly listOf("C1")
            }
        }

        test("saving a club again changes only what is different") {
            withServer {
                val (anna, ben, admin) = Triple(newUser(), newUser(), newAdmin())
                val club = Ids.new()
                admin.saveClub(club, "Climbers", anna)
                val (own, shared) = anna.pull() to anna.pull(club = club)

                admin.saveClub(club, "Climbers", anna, ben)

                anna.pull(since = own.next).changes.shouldBeEmpty()
                anna.pull(since = shared.next, club = club).changes.shouldBeEmpty()

                admin.saveClub(club, "Alpine climbers", anna, ben)

                val renamed = anna.pull(since = shared.next, club = club).changes
                renamed.records(Club.ENTITY, Club.serializer()).map { it.name } shouldContainExactly
                    listOf("Alpine climbers")
            }
        }

        test("clients cannot change clubs and memberships by a push") {
            withServer {
                val (anna, admin) = newUser() to newAdmin()
                val club = Ids.new()
                admin.saveClub(club, "Climbers", anna)
                val membership = anna.memberships().single()
                val forged = membership.copy(id = Ids.new(), owner = admin.owner)
                val joining =
                    Mutation(
                        mutationId = Ids.new(),
                        entity = ClubMembership.ENTITY.name,
                        op = MutationOp.CREATE,
                        recordId = forged.id,
                        payload = RecordPatch.createPayload(ClubMembership.ENTITY, ClubMembership.serializer(), forged),
                    )

                admin.push(joining).single().reason shouldBe RejectionReason.FORBIDDEN
                anna
                    .push(
                        delete(ClubMembership.ENTITY, membership.id),
                        update(Club.ENTITY, club, null, "name" to JsonPrimitive("Mine")),
                    ).map { it.reason }
                    .distinct() shouldContainExactly listOf(RejectionReason.FORBIDDEN)
                admin.memberships().shouldBeEmpty()
            }
        }

        test("admins see all clubs and users") {
            withServer {
                val (anna, admin) = newUser() to newAdmin()
                val club = Ids.new()
                admin.saveClub(club, "Climbers", anna)

                val clubs = GearJson.decodeFromString<ClubList>(admin.get(ClubsApi.ADMIN_CLUBS_PATH).bodyAsText()).clubs
                val users =
                    GearJson
                        .decodeFromString<UserList>(
                            admin.get(AccountApi.ADMIN_USERS_PATH).bodyAsText(),
                        ).users

                clubs shouldContain ClubDetails(club, "Climbers", setOf(anna.userId))
                users.map { it.id } shouldContainAll listOf(anna.userId, admin.userId)
            }
        }

        test("only admins manage clubs") {
            withServer {
                val anna = newUser()
                val club = Ids.new()

                anna.saveClub(club, "Mine", anna).status shouldBe HttpStatusCode.Forbidden
                anna.get(ClubsApi.ADMIN_CLUBS_PATH).status shouldBe HttpStatusCode.Forbidden
                anna.get(AccountApi.ADMIN_USERS_PATH).status shouldBe HttpStatusCode.Forbidden
                anna.memberships().shouldBeEmpty()
            }
        }

        test("a club needs a proper name and members that exist") {
            withServer {
                val admin = newAdmin()
                val club = Ids.new()

                listOf("", " ", " Climbers", "a\u0000b", "x".repeat(101)).forEach { name ->
                    admin.saveClub(club, name).status shouldBe HttpStatusCode.BadRequest
                }
                listOf(Ids.new(), "nobody").forEach { member ->
                    admin.saveClub(club, ClubChange("Climbers", setOf(member))).status shouldBe
                        HttpStatusCode.BadRequest
                }
                admin.saveClub("nonsense", "Climbers").status shouldBe HttpStatusCode.BadRequest
                val clubs = GearJson.decodeFromString<ClubList>(admin.get(ClubsApi.ADMIN_CLUBS_PATH).bodyAsText()).clubs
                clubs.map { it.id } shouldNotContain club
            }
        }
    })
