package com.floribe2000.climbinggear.server.clubs

import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubChange
import com.floribe2000.climbinggear.contract.clubs.ClubList
import com.floribe2000.climbinggear.contract.clubs.ClubsApi
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.AccessPolicy
import com.floribe2000.climbinggear.server.core.auth.asPermittedUser
import com.floribe2000.climbinggear.server.core.sync.isStorable
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.put

fun Route.clubRoutes(clubs: ClubAdministration) {
    get(ClubsApi.ADMIN_CLUBS_PATH) {
        call.asPermittedUser(AccessPolicy::canManageClubs) { call.respond(ClubList(clubs.all())) }
    }
    put("${ClubsApi.ADMIN_CLUBS_PATH}/{id}") {
        call.asPermittedUser(AccessPolicy::canManageClubs) { principal ->
            val id = call.parameters["id"].orEmpty()
            val change = call.receive<ClubChange>()
            val saved = if (Ids.isValid(id) && change.isValid()) clubs.save(principal, id, change) else null
            call.respond(saved ?: throw BadRequestException("Invalid club"))
        }
    }
}

private fun ClubChange.isValid() =
    Club.isValidName(name) &&
        name.isStorable() &&
        memberIds.size <= ClubChange.MAX_MEMBERS &&
        memberIds.all(Ids::isValid)
