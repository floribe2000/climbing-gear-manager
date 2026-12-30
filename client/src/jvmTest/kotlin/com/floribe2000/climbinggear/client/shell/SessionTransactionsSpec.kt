package com.floribe2000.climbinggear.client.shell

import com.floribe2000.climbinggear.client.core.database.SessionTransactions
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.inventory.toEntity
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SessionTransactionsSpec :
    FunSpec({
        lateinit var database: AppDatabase
        beforeTest { database = openDatabase() }
        afterTest { database.close() }

        test("leaving the screen does not undo what is being saved") {
            val session = SupervisorJob()
            val transactions = SessionTransactions(database, CoroutineScope(session + Dispatchers.Default))
            val started = CompletableDeferred<Unit>()
            val mayContinue = CompletableDeferred<Unit>()
            val screen =
                CoroutineScope(Dispatchers.Default).launch {
                    transactions.write {
                        started.complete(Unit)
                        mayContinue.await()
                        transactions.write { database.gearItemDao().save(gearItem("i1").toEntity(null)) }
                    }
                }
            started.await()

            screen.cancelAndJoin()
            mayContinue.complete(Unit)
            session.children.forEach { it.join() }

            database
                .gearItemDao()
                .all()
                .first()
                .map { it.id } shouldContainExactly listOf("i1")
        }

        test("the end of the session waits for a running transaction and undoes it") {
            val session = SupervisorJob()
            val transactions = SessionTransactions(database, CoroutineScope(session + Dispatchers.Default))
            val started = CompletableDeferred<Unit>()
            CoroutineScope(Dispatchers.Default).launch {
                transactions.write {
                    database.gearItemDao().save(gearItem("i1").toEntity(null))
                    started.complete(Unit)
                    CompletableDeferred<Unit>().await()
                }
            }
            started.await()

            session.cancelAndJoin()

            database
                .gearItemDao()
                .all()
                .first()
                .map { it.id } shouldBe emptyList()
        }

        test("the caller gets the failure, and the next transaction works") {
            val transactions = SessionTransactions(database, CoroutineScope(SupervisorJob() + Dispatchers.Default))

            shouldThrow<IllegalStateException> { transactions.write { error("something went wrong") } }

            transactions.write { 1 } shouldBe 1
        }
    })
