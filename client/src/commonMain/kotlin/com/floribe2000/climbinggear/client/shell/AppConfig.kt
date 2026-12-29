package com.floribe2000.climbinggear.client.shell

/**
 * Addresses the app talks to.
 *
 * @property serverUrl address of the server without a path
 * @property issuer address of the Keycloak realm
 */
data class AppConfig(
    val serverUrl: String,
    val issuer: String,
) {
    companion object {
        /** The server delivers the web app, and Keycloak runs next to it: `gear.example.org` and `auth.example.org`. */
        fun ofWebApp(origin: String) =
            AppConfig(serverUrl = origin, issuer = origin.replaceFirst("://gear.", "://auth.") + "/realms/gear")
    }
}
