package com.floribe2000.climbinggear.server.core.auth

import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.core.ApiError
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.sync.PushRequest
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.TestUser
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.time.Duration.Companion.minutes

class LoginSpec :
    FunSpec({
        suspend fun HttpClient.me(token: String): String =
            GearJson.decodeFromString<MeResponse>(get(AccountApi.ME_PATH) { bearerAuth(token) }.bodyAsText()).user.id

        context("every API route needs a login") {
            withData(AccountApi.ME_PATH, SyncApi.PULL_PATH) { path ->
                withServer {
                    val response = client.get(path)

                    response.status shouldBe HttpStatusCode.Unauthorized
                    GearJson.decodeFromString<ApiError>(response.bodyAsText()).code shouldBe "unauthorized"
                }
            }
        }

        test("a push needs a login as well") {
            withServer {
                val response =
                    client.post(SyncApi.PUSH_PATH) {
                        contentType(ContentType.Application.Json)
                        setBody("""{"mutations":[]}""")
                    }
                response.status shouldBe HttpStatusCode.Unauthorized
            }
        }

        context("tokens that do not prove anything are refused") {
            withData(
                mapOf(
                    "expired" to { TestIssuer.token("a", expiresIn = (-1).minutes) },
                    "for another audience, like the ID token of the web login" to
                        { TestIssuer.token("a", audience = "gear-web") },
                    "from another realm" to { TestIssuer.token("a", issuer = "https://login.example.org/realms/x") },
                    "signed with an unknown key" to { TestIssuer.token("a", signedByStranger = true) },
                    "without a subject" to { TestIssuer.token("") },
                    "not a token" to { "abc" },
                ),
            ) { token ->
                withServer {
                    client.get(AccountApi.ME_PATH) { bearerAuth(token()) }.status shouldBe HttpStatusCode.Unauthorized
                }
            }
        }

        test("if Keycloak is not reachable, the answer is not 'signed out'") {
            val unreachable = "http://127.0.0.1:1/realms/gear"
            withServer(issuer = unreachable) {
                val token = TestIssuer.token("a", issuer = unreachable)

                val response = client.get(AccountApi.ME_PATH) { bearerAuth(token) }
                response.status shouldBe HttpStatusCode.ServiceUnavailable
                GearJson.decodeFromString<ApiError>(response.bodyAsText()).code shouldBe "unavailable"
            }
        }

        test("a form of another website cannot use the session of the browser") {
            withServer {
                val token = TestIssuer.token(Ids.new())
                val user = TestUser(client, client.me(token), token)
                val body = GearJson.encodeToString(PushRequest(listOf(create(user.newItem()))))
                for (type in listOf(ContentType.Application.FormUrlEncoded, ContentType.Text.Plain)) {
                    client
                        .post(SyncApi.PUSH_PATH) {
                            bearerAuth(token)
                            contentType(type)
                            setBody(body)
                        }.status shouldBe HttpStatusCode.UnsupportedMediaType
                }
                user.items().shouldBeEmpty()
                client.post(SyncApi.PUSH_PATH) { bearerAuth(token) }.status shouldBe HttpStatusCode.UnsupportedMediaType
            }
        }
    })
