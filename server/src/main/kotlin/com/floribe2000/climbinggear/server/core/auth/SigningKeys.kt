package com.floribe2000.climbinggear.server.core.auth

import com.auth0.jwk.Jwk
import com.auth0.jwk.JwkException
import com.auth0.jwk.JwkProvider
import com.auth0.jwk.NetworkException
import com.auth0.jwk.SigningKeyNotFoundException
import com.auth0.jwk.UrlJwkProvider
import com.floribe2000.climbinggear.server.core.logging.logger
import java.net.URI
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The public keys that Keycloak signs its tokens with. They are fetched when the first token arrives and refreshed
 * every hour or when a token names an unknown key.
 *
 * Anybody can send tokens with invented keys, so refreshes are rare enough not to bother Keycloak, and they never get
 * in the way of tokens with a known key. If Keycloak does not answer, the last known keys stay valid.
 */
internal class SigningKeys(
    private val time: TimeSource = TimeSource.Monotonic,
    private val fetch: () -> List<Jwk>,
) : JwkProvider {
    private class KeySet(
        val byId: Map<String?, Jwk>,
        val fetchedAt: TimeMark,
    )

    @Volatile
    private var keys: KeySet? = null
    private var lastAttempt: TimeMark? = null

    override fun get(keyId: String?): Jwk {
        val current = keys
        val known = current?.byId?.get(keyId)
        if (known != null && current.fetchedAt.elapsedNow() < MAX_AGE) return known
        refresh()
        val refreshed = keys ?: throw NetworkException("The signing keys cannot be fetched", null)
        return refreshed.byId[keyId] ?: throw SigningKeyNotFoundException("Unknown signing key", null)
    }

    @Synchronized
    private fun refresh() {
        if (lastAttempt?.let { it.elapsedNow() < PAUSE_BETWEEN_ATTEMPTS } == true) return
        lastAttempt = time.markNow()
        try {
            keys = KeySet(fetch().associateBy { it.id }, time.markNow())
        } catch (e: JwkException) {
            log.w { "Cannot fetch the signing keys: ${e.message}, ${e.cause}" }
        }
    }

    companion object {
        private val MAX_AGE = 1.hours
        private val PAUSE_BETWEEN_ATTEMPTS = 5.seconds
        private const val TIMEOUT_MILLIS = 5_000
        private val log = logger<SigningKeys>()

        fun ofRealm(issuer: String): SigningKeys {
            val url = URI("$issuer/protocol/openid-connect/certs").toURL()
            // Cloudflare may refuse the default user agent of Java.
            val headers = mapOf("Accept" to "application/json", "User-Agent" to "climbing-gear-server")
            // A new provider every time, because it would keep the first answer forever.
            return SigningKeys { UrlJwkProvider(url, TIMEOUT_MILLIS, TIMEOUT_MILLIS, null, headers).all }
        }
    }
}
