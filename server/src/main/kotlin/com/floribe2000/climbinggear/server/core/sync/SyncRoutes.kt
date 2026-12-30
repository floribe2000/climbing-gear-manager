package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.ownership.AccessPolicy
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.PushRequest
import com.floribe2000.climbinggear.core.sync.PushResponse
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.server.core.auth.asSignedInUser
import io.ktor.http.HttpStatusCode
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
        call.asSignedInUser { user -> call.respondWithChanges(sync, OwnerRef.user(user.principal.userId)) }
    }
    get(SyncApi.clubPullPath("{club}")) {
        call.asSignedInUser { user ->
            val club = OwnerRef.club(call.parameters["club"].orEmpty())
            if (AccessPolicy.canRead(user.principal, club)) {
                call.respondWithChanges(sync, club)
            } else {
                call.respond(HttpStatusCode.Forbidden)
            }
        }
    }
}

private suspend fun ApplicationCall.respondWithChanges(
    sync: SyncService,
    owner: OwnerRef,
) {
    val since = numberParameter(SyncApi.SINCE_PARAMETER) ?: SyncApi.INITIAL_CURSOR
    val limit = numberParameter(SyncApi.LIMIT_PARAMETER) ?: SyncApi.PULL_LIMIT.toLong()
    if (since < SyncApi.INITIAL_CURSOR || limit < 1) throw BadRequestException("Number out of range")
    respond(sync.pull(owner, since, limit.coerceAtMost(SyncApi.PULL_LIMIT.toLong()).toInt()))
}

private fun ApplicationCall.numberParameter(name: String): Long? =
    request.queryParameters[name]?.let { it.toLongOrNull() ?: throw BadRequestException("$name is not a number") }
