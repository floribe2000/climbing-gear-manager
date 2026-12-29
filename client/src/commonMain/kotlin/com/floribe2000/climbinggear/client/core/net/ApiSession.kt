package com.floribe2000.climbinggear.client.core.net

/** Where the HTTP client gets its access token from. In the browser the proxy adds the token, so there is none. */
interface ApiSession {
    /** The token to send, or null to send the request without one. */
    suspend fun accessToken(): String?

    /** Called when the server refused [rejected]. Returns a new token, or null if there is none right now. */
    suspend fun renewAccessToken(rejected: String): String?

    /** The server does not accept the session any more, and renewing the token did not help. */
    suspend fun onUnauthorized()
}
