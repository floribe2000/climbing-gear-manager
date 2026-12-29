package com.floribe2000.climbinggear.server.account

import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.server.core.auth.TokenIdentity
import com.floribe2000.climbinggear.server.core.auth.UserDirectory
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.uuid.Uuid

/** The users of this server. Keycloak decides who may sign in, so everybody with a valid token gets an account. */
class Accounts(
    private val database: GearDatabase,
) : UserDirectory {
    override suspend fun signIn(identity: TokenIdentity): Principal {
        val known = database.read { find(identity) }
        val user =
            if (known != null && known.matches(identity)) {
                known
            } else {
                database.write { createOrUpdate(identity) }
            }
        return Principal(user[UsersTable.id].toString(), isAdmin = Roles.ADMIN in identity.roles)
    }

    private fun find(identity: TokenIdentity): ResultRow? =
        UsersTable
            .selectAll()
            .where { (UsersTable.issuer eq identity.issuer) and (UsersTable.subject eq identity.subject) }
            .singleOrNull()

    private fun ResultRow.matches(identity: TokenIdentity) =
        this[UsersTable.username] == identity.username && this[UsersTable.email] == identity.email

    private fun createOrUpdate(identity: TokenIdentity): ResultRow {
        // Ignored if the user exists, also if another request creates it at this moment.
        UsersTable.insertIgnore {
            it[id] = Uuid.random()
            it[issuer] = identity.issuer
            it[subject] = identity.subject
            it[username] = identity.username
            it[email] = identity.email
        }
        UsersTable.update({
            (UsersTable.issuer eq identity.issuer) and (UsersTable.subject eq identity.subject)
        }) {
            it[username] = identity.username
            it[email] = identity.email
        }
        return checkNotNull(find(identity))
    }
}
