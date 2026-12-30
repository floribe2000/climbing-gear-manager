package com.floribe2000.climbinggear.core.ownership

import kotlinx.serialization.Serializable

enum class OwnerType {
    USER,

    /** A club. */
    GROUP,
}

/**
 * Who a record belongs to.
 *
 * @property id for [OwnerType.USER] the internal user id (`users.id`), never the Keycloak `sub`; for
 * [OwnerType.GROUP] the id of the club
 */
@Serializable
data class OwnerRef(
    val type: OwnerType,
    val id: String,
) {
    /** Null if this is a user. */
    val clubId: String? get() = id.takeIf { type == OwnerType.GROUP }

    companion object {
        fun user(userId: String) = OwnerRef(OwnerType.USER, userId)

        fun club(clubId: String) = OwnerRef(OwnerType.GROUP, clubId)
    }
}
