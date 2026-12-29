package com.floribe2000.climbinggear.client.account.api

import com.floribe2000.climbinggear.contract.account.UserInfo
import kotlinx.coroutines.flow.StateFlow

/** Who is signed in. The only thing other code knows about the login. */
interface AuthSession {
    val state: StateFlow<AuthState>

    /** Signs in, or renews an expired session. Returns when the login has finished, was cancelled or has failed. */
    suspend fun login()

    /** Signs out here and at the login server. Local data of the user stays on the device. */
    suspend fun logout()
}

sealed interface AuthState {
    /** The app has just been started and does not know yet. */
    data object Starting : AuthState

    data class SignedOut(
        val problem: LoginProblem? = null,
    ) : AuthState

    /**
     * @property sessionExpired the server wants a new login before it accepts anything. What is already loaded can
     * still be read.
     */
    data class SignedIn(
        val user: UserInfo,
        val sessionExpired: Boolean = false,
    ) : AuthState
}

enum class LoginProblem {
    /** The login server or the app's server did not answer. */
    UNREACHABLE,

    /** The login was refused, or an answer made no sense. */
    FAILED,

    /** The session has ended, for example because it was not used for a long time. */
    SESSION_EXPIRED,
}
