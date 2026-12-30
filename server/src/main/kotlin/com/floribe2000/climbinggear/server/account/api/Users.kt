package com.floribe2000.climbinggear.server.account.api

/** What other slices may ask about users. Needs a running transaction. */
interface Users {
    /** Whether there is a user for every one of these ids. */
    fun exist(userIds: Set<String>): Boolean
}
