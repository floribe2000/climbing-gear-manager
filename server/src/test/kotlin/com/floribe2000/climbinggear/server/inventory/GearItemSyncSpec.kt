package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.MutationStatus.APPLIED
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.server.ALUMINIUM
import com.floribe2000.climbinggear.server.NYLON
import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.core.sync.SyncService
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.gearconfig.MaterialSync
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import org.flywaydb.core.Flyway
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
                        manufacturerSerial = "21K 0034567/089",
                        attributes = mapOf("rope.lengthM" to "60", "rope.diameterMm" to "9.8"),
                        purchaseDate = LocalDate(2024, 2, 29),
                        manufactureDate = LocalDate(2023, 12, 31),
                        firstUseDate = LocalDate(2024, 3, 1),
                        condition = Condition.RETIRED,
                        notes = "Line 1\nLine 2",
                        retiredAt = LocalDate(2026, 12, 1),
                        retiredReason = "Fall",
                        parts =
                            listOf(
                                GearPart(
                                    id = Ids.new(),
                                    name = "Seilende ✂",
                                    category = Category.SLING,
                                    materialId = ALUMINIUM,
                                    tagId = "S 1",
                                    manufacturerSerial = "22B 0001",
                                    manufactureDate = LocalDate(2022, 1, 1),
                                    firstUseDate = LocalDate(2022, 2, 1),
                                    maxLifetimeFromManufactureDaysOverride = 500,
                                    notes = "Cut off",
                                ),
                                GearPart(Ids.new(), "Rope bag", Category.OTHER, NYLON),
                            ),
                        createdAt = Instant.parse("2024-02-29T23:59:59.123456Z"),
                    )

                user.push(create(item)).single().result shouldBe APPLIED

                val stored = user.items().single()
                stored shouldBe item.copy(updatedAt = stored.updatedAt)
            }
        }

        test("an app that does not know the serial number and the parts keeps them when it edits the item") {
            withServer {
                val user = newUser()
                val sling = GearPart(Ids.new(), "Sling", Category.SLING, NYLON)
                val item = user.newItem().copy(manufacturerSerial = "21K 0034567", parts = listOf(sling))
                val edit = update(GearItem.ENTITY, item.id, null, "brand" to JsonPrimitive("Petzl"))

                user.push(create(item), edit).map { it.result } shouldContainExactly listOf(APPLIED, APPLIED)

                val stored = user.items().single()
                stored.brand shouldBe "Petzl"
                stored.manufacturerSerial shouldBe "21K 0034567"
                stored.parts shouldContainExactly listOf(sling)
            }
        }

        test("an edit replaces the whole list of parts, and can empty it") {
            withServer {
                val user = newUser()
                val (sling, loop) = List(2) { GearPart(Ids.new(), "Sling $it", Category.SLING, NYLON) }
                val item = user.newItem().copy(parts = listOf(sling))

                suspend fun edit(parts: List<GearPart>) =
                    user
                        .push(update(GearItem.ENTITY, item.id, null, "parts" to GearJson.encodeToJsonElement(parts)))
                        .single()
                        .result
                user.push(create(item))

                edit(listOf(loop, sling)) shouldBe APPLIED
                user.items().single().parts shouldContainExactly listOf(loop, sling)

                edit(emptyList()) shouldBe APPLIED
                user
                    .items()
                    .single()
                    .parts
                    .shouldBeEmpty()
            }
        }

        test("items from before have no parts when the server is updated") {
            val url = TestDatabase.create("without_parts")
            Flyway
                .configure()
                .dataSource(url, null, null)
                .target("11")
                .load()
                .migrate()
            val (id, owner) = Ids.new() to OwnerRef.user(Ids.new())
            TestDatabase.execute(
                url,
                "INSERT INTO gear_items (id, owner_type, owner_id, tag_id, category, material_id, attributes, " +
                    "condition, created_at, updated_at, server_seq) VALUES ('$id', 'USER', '${owner.id}', 'A1', " +
                    "'SLING', '$NYLON', '{}', 'GOOD', now(), now(), 1)",
            )
            GearDatabase.open(url).use { database ->
                val sync = SyncService(database, listOf(GearItemSync(MaterialSync())), { emptySet() })
                val items = sync.pull(owner, since = 0, limit = 10).changes
                items.records(GearItem.ENTITY, GearItem.serializer()).single().run {
                    tagId shouldBe "A1"
                    parts.shouldBeEmpty()
                }
            }
        }

        test("two items may carry the same tag") {
            withServer {
                val user = newUser()
                user.push(create(user.newItem("A1")), create(user.newItem("A1"))).map { it.result } shouldContainExactly
                    listOf(APPLIED, APPLIED)
            }
        }

        test("parts with an unknown material or a malformed id are rejected without failing the rest of the push") {
            withServer {
                val user = newUser()
                val sling = GearPart(Ids.new(), "Sling", Category.SLING, NYLON)
                val item = user.newItem().copy(parts = listOf(sling))
                user
                    .push(
                        create(user.newItem().copy(parts = listOf(sling.copy(materialId = Ids.new())))),
                        create(user.newItem().copy(parts = listOf(sling.copy(materialId = "nylon")))),
                        create(user.newItem().copy(parts = listOf(sling.copy(id = "sling")))),
                        create(item),
                    ).map { it.reason } shouldContainExactly
                    List(3) { RejectionReason.INVALID_PAYLOAD } + null

                user.items() shouldContainExactly listOf(item.copy(updatedAt = user.items().single().updatedAt))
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
