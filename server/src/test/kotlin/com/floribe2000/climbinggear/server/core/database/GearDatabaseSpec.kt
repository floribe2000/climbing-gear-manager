package com.floribe2000.climbinggear.server.core.database

import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.withServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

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

        test("several servers can start at the same time") {
            val url = TestDatabase.create("contested")
            val databases = List(3) { url }.parallelStream().map(GearDatabase::open).toList()

            databases shouldHaveSize 3
            databases.forEach { it.close() }
        }
    })
