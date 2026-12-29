package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.contract.account.UserInfo

/** Login with OpenID Connect and the tokens that result from it. Implemented with a library on Android. */
interface IdentityProvider {
    /** The stored access token, or null if nobody is signed in. It can be outdated. */
    suspend fun accessToken(): String?

    /** Lets the user sign in and stores the tokens. */
    suspend fun login(): LoginResult

    /**
     * Finishes a login that was interrupted, because Android may end the app while the browser is open.
     *
     * @return null if there is nothing to finish
     */
    suspend fun resumeLogin(): LoginResult?

    /** Replaces [rejected] with a new access token. Safe to call from several coroutines with the same token. */
    suspend fun renewAccessToken(rejected: String): Renewal

    /** Forgets the tokens, and ends the session at the login server in the background if it can be reached. */
    suspend fun logout()
}

enum class LoginResult { SUCCESS, CANCELLED, UNREACHABLE, FAILED }

sealed interface Renewal {
    data class Renewed(
        val accessToken: String,
    ) : Renewal

    /** The login server has ended the session. Only a new login helps. */
    data object SessionEnded : Renewal

    /** The login server did not answer. The session may still be fine. */
    data object Unavailable : Renewal
}

/** Remembers the signed-in user, so that the app can start without a network. */
interface UserStore {
    fun load(): UserInfo?

    fun save(user: UserInfo)

    fun clear()
}
