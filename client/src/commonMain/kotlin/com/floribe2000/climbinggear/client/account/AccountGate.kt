package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.core.sync.SyncGate
import com.floribe2000.climbinggear.client.core.sync.SyncProblem
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.UserInfo
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Makes sure that the server still supports this app, and that it answers for the same user the app shows.
 *
 * Android asks once per start, and again after the session had expired, because then somebody else may sign in. In the
 * browser that can happen in any other tab, so the web app asks every time.
 *
 * @param user whose data is on the screen and in the database
 * @param versionCode null for the web app, which always has the version of the server
 */
class AccountGate(
    private val user: UserInfo,
    private val session: AuthSession,
    private val updates: UserUpdates,
    private val versionCode: Int?,
    private val fetchMe: suspend () -> MeResponse,
) : SyncGate {
    private var passed = false

    override suspend fun check(): SyncProblem? {
        if (passed && versionCode != null && !session.isExpired) return null
        passed = false
        val me = fetchMe()
        // The session of this user may have been closed while the server answered.
        currentCoroutineContext().ensureActive()
        updates.onUserLoaded(me.user)
        return when {
            me.user.id != user.id -> SyncProblem.SIGNED_OUT
            versionCode != null && versionCode < me.minClientVersion -> SyncProblem.UPDATE_REQUIRED
            else -> null.also { passed = true }
        }
    }

    private val AuthSession.isExpired get() = (state.value as? AuthState.SignedIn)?.sessionExpired ?: false
}
