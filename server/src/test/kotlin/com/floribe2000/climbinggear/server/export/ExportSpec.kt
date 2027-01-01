package com.floribe2000.climbinggear.server.export

import com.floribe2000.climbinggear.contract.export.ExportApi
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.server.ALUMINIUM
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.delete
import com.floribe2000.climbinggear.server.newAdmin
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.CacheControl
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode

class ExportSpec :
    FunSpec({
        test("the export contains all records of the user and nothing of anybody else") {
            withServer {
                val (user, other) = newUser() to newUser()
                val (item, deleted) = user.newItem("A1") to user.newItem("A2")
                val kit = user.newKit(item.id)
                val inspection = user.newInspection(item.id)
                user.push(
                    create(item),
                    create(deleted),
                    create(kit),
                    create(inspection),
                    create(user.newSession(item.id)),
                )
                user.push(delete(GearItem.ENTITY, deleted.id))
                other.push(create(other.newItem()))

                val export = user.export()

                export.items shouldBe user.items()
                export.items.single().lastInspectionDate shouldBe inspection.inspectedAt
                export.kits shouldBe user.kits()
                export.inspections shouldBe user.inspections()
                export.sessions shouldBe user.sessions()
                export.sessions shouldHaveSize 1
                export.materials.map { it.id } shouldBe listOf(ALUMINIUM)
            }
        }

        test("the export of a club member contains nothing of the club") {
            withServer {
                val user = newUser()
                val club = Ids.new()
                newAdmin().saveClub(club, "Climbers", user)
                val own = user.newItem("A1")
                user.push(create(own), create(user.newItem("C1").copy(owner = OwnerRef.club(club))))

                user.export().items.map { it.id } shouldBe listOf(own.id)
            }
        }

        test("an export can be larger than one page of the synchronisation") {
            withServer {
                val user = newUser()
                repeat(2) {
                    val items = List(SyncApi.PUSH_LIMIT / 2 + 1) { create(user.newItem("A$it")) }
                    user.push(*items.toTypedArray())
                }

                user.export().items shouldHaveSize SyncApi.PUSH_LIMIT + 2
            }
        }

        test("somebody without gear gets an empty export") {
            withServer {
                val export = newUser().export()

                export.items.shouldBeEmpty()
                export.materials.shouldBeEmpty()
            }
        }

        test("a browser saves the export as a file and does not keep it in its cache") {
            withServer {
                val token = TestIssuer.token(Ids.new())
                val headers = client.get(ExportApi.EXPORT_PATH) { bearerAuth(token) }.headers

                headers[HttpHeaders.CacheControl] shouldBe "no-store"
                headers[HttpHeaders.ContentDisposition] shouldBe "attachment; filename=\"climbing-gear.json\""
            }
        }

        test("nobody gets an export without signing in") {
            withServer { client.get(ExportApi.EXPORT_PATH).status shouldBe HttpStatusCode.Unauthorized }
        }
    })
