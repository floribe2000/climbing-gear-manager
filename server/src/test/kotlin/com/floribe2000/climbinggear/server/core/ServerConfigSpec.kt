package com.floribe2000.climbinggear.server.core

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

class ServerConfigSpec :
    FunSpec({
        val complete =
            mapOf(
                "DATABASE_URL" to "jdbc:postgresql://db/gear?user=gear&password=secret",
                "OIDC_ISSUER" to "https://auth.example.org/realms/gear",
                "OIDC_AUDIENCE" to "gear-api",
            )

        test("the port has a default and the web app is optional") {
            val config = ServerConfig.fromEnvironment(complete)
            config.port shouldBe 8080
            config.webRoot shouldBe null
        }

        context("a wrong setting is named, but its value is not shown") {
            withData(
                "DATABASE_URL" to "postgresql://gear:secret@db/gear",
                "DATABASE_URL" to "",
                "OIDC_ISSUER" to " ",
                "PORT" to "secret",
                "WEB_ROOT" to "/secret",
            ) { (name, value) ->
                val error =
                    shouldThrow<IllegalArgumentException> { ServerConfig.fromEnvironment(complete + (name to value)) }
                error.message shouldContain name
                error.message shouldNotContain "secret"
            }
        }
    })
