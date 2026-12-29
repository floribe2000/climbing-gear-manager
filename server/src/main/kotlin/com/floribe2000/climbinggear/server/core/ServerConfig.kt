package com.floribe2000.climbinggear.server.core

import java.io.File

/**
 * Settings from environment variables, documented in `server/README.md`.
 *
 * @property databaseUrl JDBC URL including user and password. Never log it.
 * @property webRoot directory with the built web app, or null to run without it
 */
class ServerConfig(
    val databaseUrl: String,
    val oidcIssuer: String,
    val oidcAudience: String,
    val port: Int = DEFAULT_PORT,
    val webRoot: File? = null,
) {
    companion object {
        private const val DEFAULT_PORT = 8080

        /** Fails with the name of the offending variable, but never prints a value. */
        fun fromEnvironment(environment: Map<String, String>): ServerConfig {
            fun optional(name: String) = environment[name]?.takeIf { it.isNotBlank() }

            fun required(name: String) = requireNotNull(optional(name)) { "Environment variable $name is not set" }

            return ServerConfig(
                databaseUrl =
                    required("DATABASE_URL").also {
                        require(it.startsWith("jdbc:postgresql:")) { "DATABASE_URL has to start with jdbc:postgresql:" }
                    },
                oidcIssuer = required("OIDC_ISSUER").removeSuffix("/"),
                oidcAudience = required("OIDC_AUDIENCE"),
                port =
                    optional("PORT")?.let { requireNotNull(it.toIntOrNull()) { "PORT is not a number" } }
                        ?: DEFAULT_PORT,
                webRoot =
                    optional("WEB_ROOT")?.let(::File)?.also {
                        require(it.resolve("index.html").isFile) { "WEB_ROOT contains no index.html" }
                    },
            )
        }
    }
}
