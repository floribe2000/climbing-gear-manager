package com.floribe2000.climbinggear.server.core

import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

class WebAppSpec :
    FunSpec({
        val webRoot = tempdir()
        webRoot.resolve("index.html").writeText("<html>start</html>")
        webRoot.resolve("climbing-gear.js").writeText("run()")
        webRoot.resolve("0123456789abcdef0123.wasm").writeBytes(byteArrayOf(0, 1))

        test("the start page leads to the app") {
            withServer(webRoot = webRoot) {
                for (path in listOf("/", "/app")) {
                    val response = client.get(path)
                    response.status shouldBe HttpStatusCode.Found
                    response.headers[HttpHeaders.Location] shouldBe "/app/"
                }
            }
        }

        test("the app and all addresses of its screens show the same page, which is never outdated") {
            withServer(webRoot = webRoot) {
                for (path in listOf("/app/", "/app/index.html", "/app/items/123", "/app/dashboard?status=OVERDUE")) {
                    val response = client.get(path)
                    response.status shouldBe HttpStatusCode.OK
                    response.bodyAsText() shouldContain "start"
                    response.contentType()?.withoutParameters() shouldBe ContentType.Text.Html
                    response.headers[HttpHeaders.CacheControl] shouldBe "no-cache"
                }
            }
        }

        test("wasm files have the right type and are kept by the browser") {
            withServer(webRoot = webRoot) {
                val response = client.get("/app/0123456789abcdef0123.wasm")
                response.contentType() shouldBe ContentType.parse("application/wasm")
                response.headers[HttpHeaders.CacheControl] shouldBe "max-age=31536000, public"
            }
        }

        test("an unchanged script is not transferred again") {
            withServer(webRoot = webRoot) {
                val first = client.get("/app/climbing-gear.js")
                first.headers[HttpHeaders.CacheControl] shouldBe "no-cache"
                val tag = first.headers[HttpHeaders.ETag].orEmpty()

                client
                    .get("/app/climbing-gear.js") { header(HttpHeaders.IfNoneMatch, tag) }
                    .status shouldBe HttpStatusCode.NotModified
            }
        }

        test("missing files and files outside the app are not found") {
            withServer(webRoot = webRoot) {
                for (path in listOf("/app/missing.js", "/app/../build.gradle.kts", "/app/%2e%2e/secret.txt")) {
                    client.get(path).status shouldBeIn listOf(HttpStatusCode.NotFound, HttpStatusCode.BadRequest)
                }
            }
        }

        test("the server also runs without the web app") {
            withServer { client.get("/app/").status shouldBe HttpStatusCode.NotFound }
        }
    })
