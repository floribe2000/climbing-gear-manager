package com.floribe2000.climbinggear.server

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaInstant

const val AUDIENCE = "gear-api"

/** Stands in for Keycloak: signs access tokens and publishes the key under the same address. */
object TestIssuer {
    private const val KEY_ID = "test-key"
    private const val KEY_BITS = 2048
    private val keys = newKeys()
    private val strangerKeys = newKeys()

    val url: String by lazy {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/realms/gear/protocol/openid-connect/certs") { exchange ->
            val body = keySet().toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        "http://127.0.0.1:${server.address.port}/realms/gear"
    }

    fun token(
        subject: String,
        username: String = "climber",
        email: String? = "climber@example.org",
        roles: List<String>? = null,
        issuer: String = url,
        audience: String = AUDIENCE,
        expiresIn: Duration = 5.minutes,
        signedByStranger: Boolean = false,
    ): String =
        JWT
            .create()
            .withKeyId(KEY_ID)
            .withIssuer(issuer)
            .withAudience(audience)
            .withSubject(subject)
            .withClaim("preferred_username", username)
            .withClaim("email", email)
            .apply { if (roles != null) withClaim("realm_access", mapOf("roles" to roles)) }
            .withExpiresAt((Clock.System.now() + expiresIn).toJavaInstant())
            .sign(algorithm(if (signedByStranger) strangerKeys else keys))

    private fun newKeys(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_BITS) }.generateKeyPair()

    private fun algorithm(keys: KeyPair) = Algorithm.RSA256(keys.public as RSAPublicKey, keys.private as RSAPrivateKey)

    private fun keySet(): String {
        val key = keys.public as RSAPublicKey

        fun encode(number: java.math.BigInteger) =
            Base64.getUrlEncoder().withoutPadding().encodeToString(
                number
                    .toByteArray()
                    .dropWhile {
                        it == 0.toByte()
                    }.toByteArray(),
            )

        return """{"keys":[{"kty":"RSA","use":"sig","alg":"RS256","kid":"$KEY_ID",""" +
            """"n":"${encode(key.modulus)}","e":"${encode(key.publicExponent)}"}]}"""
    }
}
