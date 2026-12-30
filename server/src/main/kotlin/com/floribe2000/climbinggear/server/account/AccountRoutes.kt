package com.floribe2000.climbinggear.server.account

import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.account.UserList
import com.floribe2000.climbinggear.core.ownership.AccessPolicy
import com.floribe2000.climbinggear.server.core.auth.asSignedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Raise this when older apps can no longer work with this server, see `contract/README.md`. */
private const val MIN_CLIENT_VERSION = 1

private val rolesOfTheApp = setOf(Roles.ADMIN)

fun Route.accountRoutes(accounts: Accounts) {
    get(AccountApi.ME_PATH) {
        call.asSignedInUser { user ->
            val info =
                UserInfo(
                    id = user.principal.userId,
                    username = user.identity.username,
                    email = user.identity.email,
                    roles = user.identity.roles intersect rolesOfTheApp,
                )
            call.respond(MeResponse(info, MIN_CLIENT_VERSION))
        }
    }
    get(AccountApi.ADMIN_USERS_PATH) {
        call.asSignedInUser { user ->
            if (AccessPolicy.canManageClubs(user.principal)) {
                call.respond(UserList(accounts.all()))
            } else {
                call.respond(HttpStatusCode.Forbidden)
            }
        }
    }
}
