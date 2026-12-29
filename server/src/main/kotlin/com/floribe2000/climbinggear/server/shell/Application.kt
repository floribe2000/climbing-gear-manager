package com.floribe2000.climbinggear.server.shell

import com.floribe2000.climbinggear.server.core.healthRoutes
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing

private const val DEFAULT_PORT = 8080

fun main() {
    val port = System.getenv("PORT")?.toInt() ?: DEFAULT_PORT
    embeddedServer(Netty, port = port, module = Application::module).start(wait = true)
}

/** Composition root of the server: the only place that knows every slice. */
fun Application.module() {
    routing {
        healthRoutes()
    }
}
