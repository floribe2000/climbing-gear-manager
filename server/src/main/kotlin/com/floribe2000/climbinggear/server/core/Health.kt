package com.floribe2000.climbinggear.server.core

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Liveness probe: answers as long as the process handles requests. */
fun Route.healthRoutes() {
    get("/healthz") { call.respond(HttpStatusCode.OK) }
}
