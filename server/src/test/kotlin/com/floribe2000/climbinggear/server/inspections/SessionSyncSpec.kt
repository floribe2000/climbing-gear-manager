package com.floribe2000.climbinggear.server.inspections

import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.MutationStatus.APPLIED
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.newAdmin
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Instant

class SessionSyncSpec :
    FunSpec({
        test("every field of a session survives, and it can be finished later") {
            withServer {
                val user = newUser()
                val (first, second) = user.newItem("A1") to user.newItem("A2")
                val session = user.newSession(second.id, first.id).copy(notes = "Before the season")
                val inspection = user.newInspection(first.id).copy(sessionId = session.id)

                user
                    .push(create(first), create(second), create(session), create(inspection))
                    .map { it.result }
                    .distinct() shouldBe listOf(APPLIED)
                val stored = user.sessions().single()
                stored shouldBe session.copy(updatedAt = stored.updatedAt)
                user.inspections().single().sessionId shouldBe session.id

                val end = "2026-12-05T18:30:00Z"
                user.push(update(InspectionSession.ENTITY, session.id, null, "finishedAt" to JsonPrimitive(end)))
                user.sessions().single().finishedAt shouldBe Instant.parse(end)
            }
        }

        test("the members of a club continue the same session") {
            withServer {
                val (anna, ben) = newUser() to newUser()
                val club = OwnerRef.club(Ids.new())
                newAdmin().saveClub(club.id, "Climbers", anna, ben)
                val item = anna.newItem().copy(owner = club)
                val session = anna.newSession(item.id).copy(owner = club)
                anna.push(create(item), create(session))

                val title = "title" to JsonPrimitive("Spring check")
                ben.push(update(InspectionSession.ENTITY, session.id, null, title)).single().result shouldBe APPLIED

                anna
                    .pull(club = club.id)
                    .changes
                    .records(InspectionSession.ENTITY, InspectionSession.serializer())
                    .map { it.title } shouldContainExactly listOf("Spring check")
                anna.sessions().shouldBeEmpty()
            }
        }

        test("sessions that break a rule are rejected") {
            withServer {
                val (user, other) = newUser() to newUser()
                val (item, foreign) = user.newItem() to other.newItem()
                user.push(create(item))
                other.push(create(foreign))
                val valid = user.newSession(item.id)

                user
                    .push(
                        create(valid.copy(title = "")),
                        create(valid.copy(itemIds = emptyList())),
                        create(valid.copy(itemIds = listOf(item.id, foreign.id))),
                        create(valid.copy(finishedAt = Instant.DISTANT_FUTURE)),
                        create(valid.copy(notes = "a\u0000b")),
                    ).map { it.reason }
                    .distinct() shouldContainExactly listOf(RejectionReason.INVALID_PAYLOAD)

                user.sessions().shouldBeEmpty()
            }
        }
    })
