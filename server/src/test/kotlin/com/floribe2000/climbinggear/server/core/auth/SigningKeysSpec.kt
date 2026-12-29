package com.floribe2000.climbinggear.server.core.auth

import com.auth0.jwk.Jwk
import com.auth0.jwk.NetworkException
import com.auth0.jwk.SigningKeyNotFoundException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class SigningKeysSpec :
    FunSpec({
        fun key(id: String) = Jwk.fromValues(mapOf("kid" to id, "kty" to "RSA"))

        /** Keycloak with the key ids it publishes at the moment, or null if it is down. */
        class Keycloak(
            var published: List<String>? = listOf("a"),
        ) {
            var requests = 0
            val time = TestTimeSource()
            val keys =
                SigningKeys(time) {
                    requests++
                    published?.map(::key) ?: throw NetworkException("down", null)
                }
        }

        test("invented keys neither lock out others nor flood Keycloak") {
            val keycloak = Keycloak()
            repeat(100) { shouldThrow<SigningKeyNotFoundException> { keycloak.keys.get("invented $it") } }

            keycloak.keys.get("a").id shouldBe "a"
            keycloak.requests shouldBe 1
        }

        test("a new key is found, and a removed one is not accepted any longer") {
            val keycloak = Keycloak()
            keycloak.keys.get("a")
            keycloak.published = listOf("b")
            keycloak.time += 10.seconds

            keycloak.keys.get("b").id shouldBe "b"
            shouldThrow<SigningKeyNotFoundException> { keycloak.keys.get("a") }
        }

        test("known keys stay valid while Keycloak is down") {
            val keycloak = Keycloak()
            keycloak.keys.get("a")
            keycloak.published = null
            keycloak.time += 5.hours

            keycloak.keys.get("a").id shouldBe "a"
        }

        test("without any keys the problem is reported as a temporary one") {
            val keycloak = Keycloak(published = null)
            repeat(2) { shouldThrow<NetworkException> { keycloak.keys.get("a") } }
            keycloak.published = listOf("a")
            keycloak.time += 10.seconds

            keycloak.keys.get("a").id shouldBe "a"
        }
    })
