package com.floribe2000.climbinggear.server.core.database

import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.withServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode

class GearDatabaseSpec :
    FunSpec({
        test("data is still there after a restart") {
            val url = TestDatabase.create("restarted")
            lateinit var userId: String
            GearDatabase.open(url).use { database ->
                withServer(database = { database }) {
                    val user = newUser()
                    userId = user.userId
                    user.push(create(user.newItem()))
                }
            }

            GearDatabase.open(url).use { database ->
                database.read {
                    exec("SELECT owner_id FROM gear_items") { rows ->
                        generateSequence { if (rows.next()) rows.getString(1) else null }.toList()
                    }
                } shouldBe listOf(userId)
            }
        }

        test("errors do not contain the values of the statement") {
            val error =
                shouldThrow<DatabaseException> {
                    TestDatabase.shared.write {
                        exec("INSERT INTO users (id, issuer, subject) VALUES (gen_random_uuid(), 'secret', 'secret')")
                    }
                }

            error.sqlState shouldBe "23502"
            error.stackTraceToString() shouldNotContain "secret"
        }

        test("a database that is down is a temporary problem, a wrong statement is not") {
            val database = GearDatabase.open(TestDatabase.create("closed"))
            shouldThrow<DatabaseException> { database.read { exec("SELECT nonsense") } }.isTemporary shouldBe false
            withServer(database = { database }) {
                val token = TestIssuer.token(Ids.new())
                database.close()
                client.get(AccountApi.ME_PATH) { bearerAuth(token) }.status shouldBe HttpStatusCode.ServiceUnavailable
            }
        }

        test("statements that hang are cancelled") {
            TestDatabase.shared.read {
                exec("SHOW statement_timeout") { row -> row.next().let { row.getString(1) } }
            } shouldBe "20s"
        }

        test("several servers can start at the same time") {
            val url = TestDatabase.create("contested")
            val databases = List(3) { url }.parallelStream().map(GearDatabase::open).toList()

            databases shouldHaveSize 3
            databases.forEach { it.close() }
        }
    })
