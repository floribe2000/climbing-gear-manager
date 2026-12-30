package com.floribe2000.climbinggear.contract.account

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.SyncEntity
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * The signed-in user.
 *
 * @property id the internal id, used as owner id and inspector id. Not the Keycloak `sub`.
 * @property roles realm roles from Keycloak that matter to the app, see [Roles]
 */
@Serializable
data class UserInfo(
    val id: String,
    val username: String,
    val email: String? = null,
    val roles: Set<String> = emptySet(),
) {
    val isAdmin: Boolean get() = Roles.ADMIN in roles
}

object Roles {
    /** May edit materials and checklist questions, and decides about clubs and their members. */
    const val ADMIN = "gear-admin"
}

/**
 * Answer to `GET /me`.
 *
 * @property minClientVersion lowest Android `versionCode` that may still sync. An older app asks for an update.
 */
@Serializable
data class MeResponse(
    val user: UserInfo,
    val minClientVersion: Int,
)

object AccountApi {
    const val ME_PATH = "/api/v1/me"

    /** Only for admins. Answers with [UserList]. */
    const val ADMIN_USERS_PATH = "/api/v1/admin/users"
}

/** Everybody who has signed in at least once. */
@Serializable
data class UserList(
    val users: List<UserSummary>,
)

@Serializable
data class UserSummary(
    val id: String,
    val username: String,
)

/**
 * Settings that follow the user to every device. There is exactly one record per user. The server creates it at the
 * first login, and clients only update it, so two new devices cannot create it twice.
 *
 * @property id the id of the user
 * @property dueSoonWindowDays how many days before a check or a replacement is due the app starts to show it
 * @property timezone IANA name, for example `Europe/Berlin`. Like [locale] meant for messages that the server sends,
 * which do not exist yet.
 * @property locale one of [LOCALES]
 */
@Serializable
data class UserSettings(
    override val id: String,
    override val owner: OwnerRef,
    val dueSoonWindowDays: Int = DEFAULT_DUE_SOON_WINDOW_DAYS,
    val timezone: String,
    val locale: String,
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : OwnedRecord {
    companion object {
        const val DEFAULT_DUE_SOON_WINDOW_DAYS = 30
        val DUE_SOON_WINDOW_DAYS = 0..365
        val LOCALES = setOf("en", "de")
        val ENTITY = SyncEntity("userSettings")
    }
}
