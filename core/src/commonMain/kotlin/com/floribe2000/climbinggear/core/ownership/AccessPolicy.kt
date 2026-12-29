package com.floribe2000.climbinggear.core.ownership

/** The signed-in user as far as access decisions are concerned. */
data class Principal(
    val userId: String,
    val isAdmin: Boolean = false,
) {
    /** All owners whose records this user can see; also the scope of a sync pull. */
    fun ownerRefs(): Set<OwnerRef> = setOf(OwnerRef.user(userId))
}

/** The only place that decides who may see or change owned records. Groups will extend it. */
object AccessPolicy {
    fun canRead(
        principal: Principal,
        owner: OwnerRef,
    ): Boolean = owner in principal.ownerRefs()

    fun canWrite(
        principal: Principal,
        owner: OwnerRef,
    ): Boolean = owner == OwnerRef.user(principal.userId)

    /** Materials and checklist questions have no owner. Everybody reads them, only admins change them. */
    fun canWriteGlobalConfig(principal: Principal): Boolean = principal.isAdmin
}
