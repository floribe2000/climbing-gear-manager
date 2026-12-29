package com.floribe2000.climbinggear.core.ownership

import kotlinx.serialization.Serializable

enum class OwnerType {
    USER,

    /** Reserved for club and group gear. Nothing creates it yet. */
    GROUP,
}

/**
 * Who a record belongs to.
 *
 * @property id for [OwnerType.USER] the internal user id (`users.id`), never the Keycloak `sub`
 */
@Serializable
data class OwnerRef(
    val type: OwnerType,
    val id: String,
) {
    companion object {
        fun user(userId: String) = OwnerRef(OwnerType.USER, userId)
    }
}
