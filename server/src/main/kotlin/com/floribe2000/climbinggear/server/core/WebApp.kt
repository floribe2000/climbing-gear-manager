package com.floribe2000.climbinggear.server.core

import io.ktor.http.CacheControl
import io.ktor.http.HttpStatusCode
import io.ktor.server.http.content.ETagProvider
import io.ktor.server.http.content.staticFiles
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.io.File

private const val APP_PATH = "/app"
private const val ONE_YEAR_SECONDS = 365 * 24 * 60 * 60

/** Files named after their content, which never change. All others keep their name and are checked on every load. */
private val hashedName = Regex("""[0-9a-f]{16,}\.\w+""")

/** Serves the built web app under `/app/`, so that `/` stays free for a public start page. */
fun Route.webApp(root: File) {
    get("/") { call.respondRedirect("$APP_PATH/") }
    // Without the slash the browser would look for the scripts of the page in the wrong directory.
    get(APP_PATH) { call.respondRedirect("$APP_PATH/") }

    staticFiles("$APP_PATH/", root) {
        etag(ETagProvider.StrongSha256)
        cacheControl { file ->
            listOf(
                if (hashedName.matches(file.name)) {
                    CacheControl.MaxAge(ONE_YEAR_SECONDS, visibility = CacheControl.Visibility.Public)
                } else {
                    CacheControl.NoCache(null)
                },
            )
        }
        // Addresses like /app/items/<id> are screens of the app, not files.
        fallback { path, call ->
            if (path.substringAfterLast('/').contains('.')) {
                call.respond(HttpStatusCode.NotFound)
            } else {
                call.response.header("Cache-Control", "no-cache")
                call.respondFile(root.resolve("index.html"))
            }
        }
    }
}
