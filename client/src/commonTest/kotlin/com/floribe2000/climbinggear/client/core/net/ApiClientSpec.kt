package com.floribe2000.climbinggear.client.core.net

import com.floribe2000.climbinggear.core.ApiError
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.io.IOException

private class FakeSession(
    var token: String? = "old",
    val renewed: String? = "new",
) : ApiSession {
    var unauthorized = 0

    override suspend fun accessToken() = token

    override suspend fun renewAccessToken(rejected: String) = renewed

    override suspend fun onUnauthorized() {
        unauthorized++
    }
}

private const val ANSWER = """{"code":"a","message":"b","addedLater":1}"""

class ApiClientSpec :
    FunSpec({
        val requests = mutableListOf<HttpRequestData>()

        fun client(
            session: ApiSession,
            answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
        ): ApiClient {
            requests.clear()
            val engine =
                MockEngine { request ->
                    requests += request
                    answer(request)
                }
            return ApiClient(HttpClient(engine), "https://gear.example.org", session)
        }

        suspend fun ApiClient.test() = get("/test", ApiError.serializer(), mapOf("since" to 5L))

        test("requests carry the token and ids that connect logs and traces") {
            val answer = client(FakeSession()) { respond(ANSWER) }.test()

            answer shouldBe ApiError("a", "b")
            val request = requests.single()
            request.url.toString() shouldBe "https://gear.example.org/test?since=5"
            request.headers[HttpHeaders.Authorization] shouldBe "Bearer old"
            request.headers["traceparent"]!! shouldMatch "00-[0-9a-f]{32}-[0-9a-f]{16}-01"
        }

        test("a refused token is renewed and the request repeated") {
            val session = FakeSession()
            val client =
                client(session) { request ->
                    if (request.headers[HttpHeaders.Authorization] == "Bearer new") {
                        respond(ANSWER)
                    } else {
                        respondError(HttpStatusCode.Unauthorized)
                    }
                }

            client.test() shouldBe ApiError("a", "b")

            requests.map { it.headers.getAll(HttpHeaders.Authorization) } shouldContainExactly
                listOf(listOf("Bearer old"), listOf("Bearer new"))
            session.unauthorized shouldBe 0
        }

        test("without a valid token the session is reported as expired") {
            val session = FakeSession(renewed = null)

            shouldThrow<ApiException.Unauthorized> {
                client(session) { respondError(HttpStatusCode.Unauthorized) }.test()
            }

            session.unauthorized shouldBe 1
        }

        test("in the browser no token is sent") {
            client(FakeSession(token = null)) { respond(ANSWER) }.test()

            requests.single().headers[HttpHeaders.Authorization] shouldBe null
        }

        test("failures are told apart") {
            shouldThrow<ApiException.Unreachable> { client(FakeSession()) { throw IOException("no network") }.test() }
            shouldThrow<ApiException.Failed> {
                client(FakeSession()) { respondError(HttpStatusCode.ServiceUnavailable) }.test()
            }.status shouldBe 503
            // For example the page of a proxy instead of the API's answer.
            shouldThrow<ApiException.Failed> { client(FakeSession()) { respond("<html>") }.test() }
            shouldThrow<ApiException.Failed> { client(FakeSession()) { respondError(HttpStatusCode.Found) }.test() }
        }

        test("a body is sent as JSON") {
            client(FakeSession()) { respond(ANSWER) }
                .post("/test", ApiError("x", "y"), ApiError.serializer(), ApiError.serializer())

            val body = requests.single().body as TextContent
            body.text shouldBe """{"code":"x","message":"y"}"""
            body.contentType.toString() shouldBe "application/json"
        }
    })
