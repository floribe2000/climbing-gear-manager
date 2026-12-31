package com.floribe2000.climbinggear.client.core.sync

import kotlin.time.Instant

/** Why the last synchronisation did not finish. */
enum class SyncProblem {
    OFFLINE,

    /** The server answered with an error, or something else went wrong. */
    FAILED,

    /** The user has to sign in again. */
    SIGNED_OUT,

    /** The server does not support this app version any more. */
    UPDATE_REQUIRED,
}

/**
 * What the app knows about the synchronisation.
 *
 * @property problem of the last attempt, null if it succeeded or there was none yet
 * @property pendingChanges number of changes that the server has not confirmed yet
 * @property syncedAt the last time everything was up to date, null if this device never was
 * @property rejectedChanges number of changes that the server has refused and the user has not dismissed yet
 */
data class SyncState(
    val isSyncing: Boolean = false,
    val problem: SyncProblem? = null,
    val pendingChanges: Int = 0,
    val syncedAt: Instant? = null,
    val rejectedChanges: Int = 0,
) {
    val hasSynced: Boolean get() = syncedAt != null

    /** As long as this is true, a missing record does not mean that it does not exist. */
    val isFirstSync: Boolean get() = !hasSynced && problem == null
}

/** Something the user should hear about once. */
enum class SyncNotice {
    /** A change replaced a newer one from another device. */
    OVERWROTE_NEWER,

    /** The server refused a change. */
    CHANGE_REJECTED,
}
