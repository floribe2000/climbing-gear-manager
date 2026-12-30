package com.floribe2000.climbinggear.core.sync

/** Where the sync endpoints live and how much they transfer at once. */
object SyncApi {
    const val PUSH_PATH = "/api/v1/sync/push"
    const val PULL_PATH = "/api/v1/sync/pull"

    /**
     * Where to pull the records of a club. [PULL_PATH] never contains them, because older apps would show them among
     * the user's own gear. A separate path, because an older server would ignore a parameter that it does not know.
     */
    fun clubPullPath(clubId: String) = "/api/v1/sync/clubs/$clubId/pull"

    /** Cursor of a client that has never pulled. */
    const val INITIAL_CURSOR = 0L

    const val SINCE_PARAMETER = "since"
    const val LIMIT_PARAMETER = "limit"
    const val PULL_LIMIT = 500

    /** Largest number of mutations in one push. A longer outbox is sent in several requests. */
    const val PUSH_LIMIT = 500
}
