package com.floribe2000.climbinggear.contract.clubs

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.SyncEntity
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * A club that owns gear. Read-only for clients, see [ClubsApi].
 *
 * @property owner the club itself, so that the record reaches everybody who may see the club's gear
 */
@Serializable
data class Club(
    override val id: String,
    override val owner: OwnerRef,
    val name: String,
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : OwnedRecord {
    companion object {
        val ENTITY = SyncEntity("club")

        private const val MAX_NAME_LENGTH = 100

        /** Whether a club can have this name. Spaces around it have to be removed before. */
        fun isValidName(name: String): Boolean =
            name.isNotEmpty() && name == name.trim() && name.length <= MAX_NAME_LENGTH &&
                name.none { it.isISOControl() }
    }
}

/**
 * Says that a user belongs to a club. Read-only for clients.
 *
 * It belongs to the member and is therefore part of the user's own records. Its tombstone tells the app to remove
 * everything of the club.
 */
@Serializable
data class ClubMembership(
    override val id: String,
    override val owner: OwnerRef,
    val clubId: String,
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : OwnedRecord {
    companion object {
        val ENTITY = SyncEntity("clubMembership")
    }
}

/** How an admin manages clubs. */
object ClubsApi {
    /**
     * `GET` answers with [ClubList]. `PUT /<id>` takes a [ClubChange] and answers with [ClubDetails], or with status
     * 400 if the name is not valid or a member does not exist. It creates the club if there is none with this id. If
     * two admins change a club at the same time, the later change wins as a whole.
     */
    const val ADMIN_CLUBS_PATH = "/api/v1/admin/clubs"
}

@Serializable
data class ClubList(
    val clubs: List<ClubDetails>,
)

/** @property memberIds ids of the users who belong to the club */
@Serializable
data class ClubDetails(
    val id: String,
    val name: String,
    val memberIds: Set<String>,
)

/** @property memberIds everybody who belongs to the club from now on; all others leave it */
@Serializable
data class ClubChange(
    val name: String,
    val memberIds: Set<String>,
) {
    companion object {
        const val MAX_MEMBERS = 1000
    }
}
