package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.core.sync.SyncGate
import com.floribe2000.climbinggear.client.core.sync.SyncProblem
import com.floribe2000.climbinggear.contract.account.MeResponse

/**
 * Checks once per start, and again after the session had expired, who is signed in and whether the server still
 * supports this app.
 *
 * @param versionCode null for the web app, which always has the version of the server
 */
class AccountGate(
    private val session: AuthSession,
    private val updates: UserUpdates,
    private val versionCode: Int?,
    private val fetchMe: suspend () -> MeResponse,
) : SyncGate {
    private var passed = false

    override suspend fun check(): SyncProblem? {
        if (passed && !session.isExpired) return null
        val me = fetchMe()
        updates.onUserLoaded(me.user)
        passed = versionCode == null || versionCode >= me.minClientVersion
        return if (passed) null else SyncProblem.UPDATE_REQUIRED
    }

    private val AuthSession.isExpired get() = (state.value as? AuthState.SignedIn)?.sessionExpired ?: false
}
