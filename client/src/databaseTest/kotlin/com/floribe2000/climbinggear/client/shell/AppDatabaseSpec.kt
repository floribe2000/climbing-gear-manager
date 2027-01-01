package com.floribe2000.climbinggear.client.shell

import com.floribe2000.climbinggear.client.account.toEntity
import com.floribe2000.climbinggear.client.account.toSettings
import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncStateEntity
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.gearconfig.toEntity
import com.floribe2000.climbinggear.client.gearconfig.toQuestion
import com.floribe2000.climbinggear.client.inspections.toEntity
import com.floribe2000.climbinggear.client.inspections.toInspection
import com.floribe2000.climbinggear.client.inspections.toSession
import com.floribe2000.climbinggear.client.inventory.toEntity
import com.floribe2000.climbinggear.client.inventory.toItem
import com.floribe2000.climbinggear.client.inventory.toKit
import com.floribe2000.climbinggear.client.question
import com.floribe2000.climbinggear.client.session
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.client.testTime
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.client.userSettings
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.MutationOp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** Runs on the JVM and in the browser, where it proves that Room works on the in-memory worker database. */
class AppDatabaseSpec :
    FunSpec({
        suspend fun withDatabase(test: suspend (AppDatabase) -> Unit) {
            val database = openDatabase()
            try {
                test(database)
            } finally {
                database.close()
            }
        }

        fun mutation(id: String) =
            OutboxEntity(
                mutationId = id,
                entity = "item",
                op = MutationOp.UPDATE,
                recordId = "i1",
                payloadJson = """{"notes":"Ümläut"}""",
                baseUpdatedAt = testTime,
                createdAt = testTime,
            )

        test("the outbox keeps its order and all values") {
            withDatabase { database ->
                val dao = database.syncDao()

                dao.enqueue(mutation("b"))
                dao.enqueue(mutation("a"))
                dao.enqueue(mutation("c"))
                dao.remove("a")

                dao.mutationsAfter(position = 0, limit = 10) shouldContainExactly
                    listOf(mutation("b").copy(position = 1), mutation("c").copy(position = 3))
                dao.mutationsAfter(position = 1, limit = 10).map { it.mutationId } shouldContainExactly listOf("c")
            }
        }

        test("the cursor is replaced, not added") {
            withDatabase { database ->
                val dao = database.syncDao()
                dao.state() shouldBe null

                dao.saveState(SyncStateEntity(cursor = 7, appVersion = "1"))
                val newest = SyncStateEntity(cursor = 9_007_199_254_740_991, appVersion = "1", syncedAt = testTime)
                dao.saveState(newest)

                dao.state() shouldBe newest
            }
        }

        test("an item keeps all values") {
            withDatabase { database ->
                val item =
                    gearItem("i1", condition = Condition.RETIRED).copy(
                        brand = "Petzl",
                        manufacturerSerial = "21K 0034567",
                        attributes = mapOf("ropeLengthMeters" to "60"),
                        manufactureDate = testDay,
                        retiredAt = testDay,
                        lastInspectionDate = testDay,
                        parts = listOf(gearPart("Sling"), gearPart("Carabiner", manufactureDate = null)),
                    )

                database.gearItemDao().save(item.toEntity(serverUpdatedAt = testTime))

                database.gearItemDao().find("i1")?.toItem(lastInspectionDate = testDay) shouldBe item
            }
        }

        test("a question keeps all values") {
            withDatabase { database ->
                val question =
                    question().copy(
                        helpText = LocalizedText("Look closely", "Sieh genau hin"),
                        type = QuestionType.CHOICE,
                        choices = listOf(QuestionChoice(LocalizedText("deep", "tief"), fails = true)),
                        failAnswer = null,
                        archived = true,
                    )
                val dao = database.questionDao()

                dao.save(question.toEntity())
                dao.save(question().copy(id = "q2").toEntity())

                dao.all().first().map { it.toQuestion() } shouldContainExactly
                    listOf(question, question().copy(id = "q2"))
            }
        }

        test("a kit keeps all values, and kits are sorted by name") {
            withDatabase { database ->
                val kit =
                    Kit(
                        id = "k1",
                        owner = OwnerRef.user(testUser.id),
                        name = "sport",
                        description = "Größe L",
                        itemIds = listOf("b", "a"),
                        createdAt = testTime,
                        updatedAt = testTime,
                    )
                val dao = database.kitDao()

                dao.save(kit.toEntity(serverUpdatedAt = testTime))
                dao.save(kit.copy(id = "k2", name = "Alpine").toEntity(serverUpdatedAt = null))

                dao.find("k1")?.toKit() shouldBe kit
                dao.all().first().map { it.name } shouldContainExactly listOf("Alpine", "sport")
            }
        }

        test("a session keeps all values, and the newest one comes first") {
            withDatabase { database ->
                val session = session("s1", "i2", "i1").copy(finishedAt = testTime + 1.hours, notes = "In the hall")
                val dao = database.sessionDao()

                dao.save(session.toEntity(serverUpdatedAt = testTime))
                dao.save(session.copy(id = "s2", startedAt = testTime + 1.days).toEntity(serverUpdatedAt = null))

                dao.find("s1")?.toSession() shouldBe session
                dao.all().first().map { it.id } shouldContainExactly listOf("s2", "s1")
            }
        }

        test("an inspection keeps all values, and the newest one counts") {
            withDatabase { database ->
                val inspection =
                    Inspection(
                        id = "n1",
                        owner = OwnerRef.user(testUser.id),
                        itemId = "i1",
                        inspectedAt = testDay,
                        inspectorId = testUser.id,
                        outcome = InspectionOutcome.PASS,
                        resultingCondition = Condition.GOOD,
                        notes = "ok",
                        answers = listOf(InspectionAnswer("q1", "All stitches intact?", valueBool = true)),
                        createdAt = testTime,
                        updatedAt = testTime,
                    )
                val dao = database.inspectionDao()

                dao.save(inspection.toEntity(serverUpdatedAt = testTime))
                dao.save(
                    inspection.copy(id = "n2", inspectedAt = LocalDate(2020, 1, 1)).toEntity(serverUpdatedAt = null),
                )

                dao.find("n1")?.toInspection() shouldBe inspection
                dao.lastInspectionDate("i1") shouldBe testDay
                dao.lastInspectionDate("i2") shouldBe null
            }
        }

        test("the settings keep all values") {
            withDatabase { database ->
                database.userSettingsDao().save(userSettings(dueSoonWindowDays = 14).toEntity(testTime))

                database.userSettingsDao().find()?.toSettings() shouldBe userSettings(dueSoonWindowDays = 14)
            }
        }

        test("a failed transaction leaves nothing behind") {
            withDatabase { database ->
                shouldThrow<IllegalStateException> {
                    database.write {
                        database.syncDao().enqueue(mutation("a"))
                        database.write { database.syncDao().enqueue(mutation("b")) }
                        error("something went wrong")
                    }
                }

                database.syncDao().mutationsAfter(position = 0, limit = 10).shouldBeEmpty()
            }
        }

        test("two databases do not share data") {
            withDatabase { first ->
                withDatabase { second ->
                    first.syncDao().enqueue(mutation("a"))

                    second.syncDao().mutationsAfter(position = 0, limit = 10).shouldBeEmpty()
                }
            }
        }
    })
