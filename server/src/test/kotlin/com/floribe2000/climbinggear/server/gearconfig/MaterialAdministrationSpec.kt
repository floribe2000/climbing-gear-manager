package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.MaterialList
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.server.ALUMINIUM
import com.floribe2000.climbinggear.server.NYLON
import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.newAdmin
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.time.Instant

/** Has a database of its own, because materials are the same for everybody and other tests rely on them. */
class MaterialAdministrationSpec :
    FunSpec({
        val database = GearDatabase.open(TestDatabase.create("materials"))
        afterSpec { database.close() }

        fun newMaterial(name: String = "Stainless steel") =
            Material(Ids.new(), name, sortOrder = 60, updatedAt = Instant.parse("2026-12-01T10:00:00Z"))

        test("a new material reaches everybody and can be used at once") {
            withServer(database = { database }) {
                val (admin, anna) = newAdmin() to newUser()
                val cursor = anna.pull().next
                val material = newMaterial().copy(maxLifetimeFromFirstUseDays = 3652)

                val response = admin.saveMaterials(material)

                response.status shouldBe HttpStatusCode.OK
                val stored =
                    anna
                        .pull(since = cursor)
                        .changes
                        .records(Material.ENTITY, Material.serializer())
                        .single()
                stored shouldBe material.copy(updatedAt = stored.updatedAt)
                GearJson.decodeFromString<MaterialList>(response.bodyAsText()).materials shouldContainExactly
                    listOf(stored)
                val item = anna.newItem().copy(materialId = material.id)
                anna.push(create(item)).single().result shouldBe MutationStatus.APPLIED
            }
        }

        test("a changed material replaces the old one, and what is the same is not sent again") {
            withServer(database = { database }) {
                val (admin, anna) = newAdmin() to newUser()
                val before = anna.pull()
                val materials = before.changes.records(Material.ENTITY, Material.serializer())
                val nylon = materials.single { it.id == NYLON }
                val aluminium = materials.single { it.id == ALUMINIUM }

                admin.saveMaterials(nylon.copy(checkIntervalDays = 180, archived = true), aluminium)

                val changed = anna.pull(since = before.next).changes.records(Material.ENTITY, Material.serializer())
                changed.map { Triple(it.id, it.checkIntervalDays, it.archived) } shouldContainExactly
                    listOf(Triple(NYLON, 180, true))
                changed.single().maxLifetimeFromManufactureDays shouldBe nylon.maxLifetimeFromManufactureDays
            }
        }

        test("an outdated material does not undo what another admin has changed") {
            withServer(database = { database }) {
                val admin = newAdmin()
                val material = newMaterial("Dyneema")
                val answer = admin.saveMaterials(material)
                val loaded = GearJson.decodeFromString<MaterialList>(answer.bodyAsText()).materials.single()
                admin.saveMaterials(loaded.copy(checkIntervalDays = 90)).status shouldBe HttpStatusCode.OK
                val before = admin.pull().next

                val other = newMaterial("Kevlar")
                admin.saveMaterials(other, loaded.copy(sortOrder = 70)).status shouldBe HttpStatusCode.Conflict

                admin.pull(since = before).changes.shouldBeEmpty()
                // Without a change there is nothing to undo, for example if the answer was lost and the app asks again.
                admin.saveMaterials(loaded.copy(checkIntervalDays = 90)).status shouldBe HttpStatusCode.OK
            }
        }

        test("if one material is not valid, none is saved") {
            withServer(database = { database }) {
                val admin = newAdmin()
                val before = admin.pull().next

                listOf(
                    newMaterial(name = ""),
                    newMaterial(name = "a\u0000b"),
                    newMaterial().copy(checkIntervalDays = 0),
                    newMaterial().copy(id = "steel"),
                ).forEach { invalid ->
                    admin.saveMaterials(newMaterial(), invalid).status shouldBe HttpStatusCode.BadRequest
                }

                admin.pull(since = before).changes.shouldBeEmpty()
            }
        }

        test("only admins change materials") {
            withServer(database = { database }) {
                val anna = newUser()
                val before = anna.pull().next

                anna.saveMaterials(newMaterial()).status shouldBe HttpStatusCode.Forbidden

                anna.pull(since = before).changes.shouldBeEmpty()
                anna.materials().map { it.id } shouldContain ALUMINIUM
            }
        }
    })
