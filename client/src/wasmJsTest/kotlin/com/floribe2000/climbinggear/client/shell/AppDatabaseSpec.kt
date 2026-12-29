package com.floribe2000.climbinggear.client.shell

import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncStateEntity
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first

/** Runs in the browser as well, where it proves that Room works on the in-memory worker database. */
class AppDatabaseSpec :
    FunSpec({
        fun mutation(id: String) =
            OutboxEntity(
                mutationId = id,
                entity = "item",
                op = "UPDATE",
                recordId = "i1",
                payloadJson = """{"notes":"Ümläut"}""",
                baseUpdatedAt = null,
                createdAt = 1_798_542_000_123,
            )

        test("the outbox keeps its order and all values") {
            val database = openDatabase()
            val dao = database.syncDao()

            dao.enqueue(mutation("b"))
            dao.enqueue(mutation("a"))
            dao.enqueue(mutation("c"))
            dao.remove("a")

            dao.outbox().first() shouldContainExactly
                listOf(mutation("b").copy(position = 1), mutation("c").copy(position = 3))
            database.close()
        }

        test("the cursor is replaced, not added") {
            val database = openDatabase()
            val dao = database.syncDao()

            dao.cursor() shouldBe null
            dao.saveState(SyncStateEntity(cursor = 7))
            dao.saveState(SyncStateEntity(cursor = 9_007_199_254_740_991))

            dao.cursor() shouldBe 9_007_199_254_740_991
            database.close()
        }

        test("two databases do not share data") {
            val first = openDatabase()
            val second = openDatabase()

            first.syncDao().enqueue(mutation("a"))

            second.syncDao().outbox().first() shouldBe emptyList()
            first.close()
            second.close()
        }
    })
