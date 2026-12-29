package com.floribe2000.climbinggear.server.account

import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class AccountSpec :
    FunSpec({
        suspend fun HttpClient.me(token: String): UserInfo =
            GearJson.decodeFromString<MeResponse>(get(AccountApi.ME_PATH) { bearerAuth(token) }.bodyAsText()).user

        test("the first visit creates an account with an id of its own") {
            withServer {
                val subject = Ids.new()
                val user = client.me(TestIssuer.token(subject, username = "anna", email = "anna@example.org"))

                Ids.isValid(user.id) shouldBe true
                user.id shouldNotBe subject
                user.username shouldBe "anna"
                user.email shouldBe "anna@example.org"
            }
        }

        test("a user keeps the id when name and address change") {
            withServer {
                val subject = Ids.new()
                val before = client.me(TestIssuer.token(subject, username = "anna"))
                val after = client.me(TestIssuer.token(subject, username = "anna.b", email = null))

                after.id shouldBe before.id
                after.username shouldBe "anna.b"
                after.email shouldBe null
            }
        }

        test("two first requests at the same time create one account") {
            withServer {
                val token = TestIssuer.token(Ids.new())
                val users = coroutineScope { List(8) { async { client.me(token) } }.awaitAll() }

                users.distinctBy { it.id } shouldHaveSize 1
            }
        }

        test("only roles that matter to the app are passed on") {
            withServer {
                val user = client.me(TestIssuer.token(Ids.new(), roles = listOf("gear-admin", "offline_access")))
                user.roles shouldBe setOf("gear-admin")
                user.isAdmin shouldBe true

                client.me(TestIssuer.token(Ids.new())).isAdmin shouldBe false
            }
        }
    })
