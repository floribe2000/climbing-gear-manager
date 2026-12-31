package com.floribe2000.climbinggear.core.ownership

/**
 * The signed-in user as far as access decisions are concerned.
 *
 * @property clubIds the clubs the user belongs to
 */
data class Principal(
    val userId: String,
    val isAdmin: Boolean = false,
    val clubIds: Set<String> = emptySet(),
) {
    /** All owners whose records this user can see. */
    fun ownerRefs(): Set<OwnerRef> = clubIds.mapTo(mutableSetOf(OwnerRef.user(userId)), OwnerRef::club)
}

/** The only place that decides who may see or change owned records. */
object AccessPolicy {
    fun canRead(
        principal: Principal,
        owner: OwnerRef,
    ): Boolean = owner in principal.ownerRefs()

    /** Every member of a club may change its gear. Permissions of single members will be decided here. */
    fun canWrite(
        principal: Principal,
        owner: OwnerRef,
    ): Boolean = owner in principal.ownerRefs()

    /** Materials and checklist questions have no owner. Everybody reads them, only admins change them. */
    fun canWriteGlobalConfig(principal: Principal): Boolean = principal.isAdmin

    /** Creating clubs and choosing their members. It does not include access to the gear of a club. */
    fun canManageClubs(principal: Principal): Boolean = principal.isAdmin
}
