package com.floribe2000.climbinggear.server.clubs.api

/** Who belongs to which club. Needs a running transaction. */
interface Memberships {
    /** The ids of all clubs the user belongs to. */
    fun clubsOf(userId: String): Set<String>
}
