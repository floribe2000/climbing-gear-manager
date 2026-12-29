package com.floribe2000.climbinggear.server.core.auth

import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.core.ApiError
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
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
        context("every API route needs a login") {
            withData(AccountApi.ME_PATH, SyncApi.PULL_PATH) { path ->
                withServer {
                    val response = client.get(path)

                    response.status shouldBe HttpStatusCode.Unauthorized
                    GearJson.decodeFromString<ApiError>(response.bodyAsText()).code shouldBe "unauthorized"
                }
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

                client.get(AccountApi.ME_PATH) { bearerAuth(token) }.status shouldBe HttpStatusCode.ServiceUnavailable
            }
        }

        test("a form of another website cannot use the session of the browser") {
            withServer {
                val token = TestIssuer.token("a")
                for (type in listOf(ContentType.Application.FormUrlEncoded, ContentType.Text.Plain)) {
                    client
                        .post(SyncApi.PUSH_PATH) {
                            bearerAuth(token)
                            contentType(type)
                            setBody("""{"mutations":[]}""")
                        }.status shouldBe HttpStatusCode.UnsupportedMediaType
                }
                client.post(SyncApi.PUSH_PATH) { bearerAuth(token) }.status shouldBe HttpStatusCode.UnsupportedMediaType
            }
        }
    })
