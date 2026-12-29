package com.floribe2000.climbinggear.server.core

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

const val LIVENESS_PATH = "/healthz"
const val READINESS_PATH = "/readyz"

/**
 * Probes for Kubernetes, reachable without a login. Liveness does not look at the database, because restarting the
 * server would not repair it.
 */
fun Route.healthRoutes(isReady: suspend () -> Boolean) {
    get(LIVENESS_PATH) { call.respond(HttpStatusCode.OK) }
    get(READINESS_PATH) {
        call.respond(if (isReady()) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable)
    }
}
