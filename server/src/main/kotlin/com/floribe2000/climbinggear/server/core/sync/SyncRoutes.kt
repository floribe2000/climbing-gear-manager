package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.sync.PushRequest
import com.floribe2000.climbinggear.core.sync.PushResponse
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.server.core.auth.asSignedInUser
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

fun Route.syncRoutes(sync: SyncService) {
    post(SyncApi.PUSH_PATH) {
        call.asSignedInUser { user ->
            val mutations = call.receive<PushRequest>().mutations
            if (mutations.size > SyncApi.PUSH_LIMIT) throw BadRequestException("Too many mutations")
            call.respond(PushResponse(sync.push(user.principal, mutations)))
        }
    }
    get(SyncApi.PULL_PATH) {
        call.asSignedInUser { user ->
            val since = call.numberParameter(SyncApi.SINCE_PARAMETER) ?: SyncApi.INITIAL_CURSOR
            val limit = call.numberParameter(SyncApi.LIMIT_PARAMETER) ?: SyncApi.PULL_LIMIT.toLong()
            if (since < SyncApi.INITIAL_CURSOR || limit < 1) throw BadRequestException("Number out of range")
            val page = sync.pull(user.principal, since, limit.coerceAtMost(SyncApi.PULL_LIMIT.toLong()).toInt())
            call.respond(page)
        }
    }
}

private fun ApplicationCall.numberParameter(name: String): Long? =
    request.queryParameters[name]?.let { it.toLongOrNull() ?: throw BadRequestException("$name is not a number") }
