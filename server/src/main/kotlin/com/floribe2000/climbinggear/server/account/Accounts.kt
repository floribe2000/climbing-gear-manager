package com.floribe2000.climbinggear.server.account

import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.contract.account.UserSummary
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.server.account.api.Users
import com.floribe2000.climbinggear.server.clubs.api.Memberships
import com.floribe2000.climbinggear.server.core.auth.TokenIdentity
import com.floribe2000.climbinggear.server.core.auth.UserDirectory
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.core.sync.StoredRecord
import com.floribe2000.climbinggear.server.core.sync.SyncService
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.leftJoin
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.uuid.Uuid

/** The users of this server. Keycloak decides who may sign in, so everybody with a valid token gets an account. */
class Accounts(
    private val database: GearDatabase,
    private val memberships: Memberships,
    private val sync: SyncService,
) : UserDirectory,
    Users {
    override suspend fun signIn(identity: TokenIdentity): Principal =
        database.read { find(identity)?.takeIf { it.isUpToDate(identity) }?.toPrincipal(identity) }
            ?: createOrUpdate(identity)

    private suspend fun createOrUpdate(identity: TokenIdentity): Principal {
        val (principal, hasSettings) =
            database.write { createOrUpdateUser(identity).let { it.toPrincipal(identity) to it.hasSettings } }
        // If this fails, the next request tries it again.
        if (!hasSettings) sync.write(principal) { createMissingSettings(principal.userId, it) }
        return principal
    }

    override fun exist(userIds: Set<String>): Boolean {
        val ids = userIds.map(Uuid::parse)
        return UsersTable.selectAll().where { UsersTable.id inList ids }.count() == ids.size.toLong()
    }

    suspend fun all(): List<UserSummary> =
        database.read {
            UsersTable
                .selectAll()
                .orderBy(UsersTable.username)
                .map { UserSummary(it[UsersTable.id].toString(), it[UsersTable.username]) }
        }

    private fun ResultRow.toPrincipal(identity: TokenIdentity): Principal {
        val userId = this[UsersTable.id].toString()
        return Principal(userId, isAdmin = Roles.ADMIN in identity.roles, clubIds = memberships.clubsOf(userId))
    }

    private fun find(identity: TokenIdentity): ResultRow? =
        UsersTable
            .leftJoin(UserSettingsTable, { UsersTable.id }, { UserSettingsTable.id })
            .selectAll()
            .where { (UsersTable.issuer eq identity.issuer) and (UsersTable.subject eq identity.subject) }
            .singleOrNull()

    /** They can be missing if a server of an older version has created the user. */
    private val ResultRow.hasSettings get() = getOrNull(UserSettingsTable.id) != null

    private fun ResultRow.isUpToDate(identity: TokenIdentity) =
        this[UsersTable.username] == identity.username &&
            this[UsersTable.email] == identity.email &&
            hasSettings

    private fun createOrUpdateUser(identity: TokenIdentity): ResultRow {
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

    private fun createMissingSettings(
        userId: String,
        write: SyncWrite,
    ) {
        if (UserSettingsTable.find(userId) != null) return
        val stamp = write.stamp(UserSettings.ENTITY, userId, previousUpdatedAt = null)
        val settings =
            UserSettings(
                id = userId,
                owner = OwnerRef.user(userId),
                timezone = DEFAULT_TIMEZONE,
                locale = DEFAULT_LOCALE,
                createdAt = stamp.updatedAt,
                updatedAt = stamp.updatedAt,
            )
        UserSettingsTable.insert(StoredRecord(settings, stamp.serverSeq))
    }

    private companion object {
        /** Nobody can choose these two yet. Migration V8 gave the same to everybody who was there before. */
        const val DEFAULT_TIMEZONE = "UTC"
        const val DEFAULT_LOCALE = "en"
    }
}
