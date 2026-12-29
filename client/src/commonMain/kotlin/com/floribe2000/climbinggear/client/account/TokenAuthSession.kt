package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.account.api.LoginProblem
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.client.core.net.ApiSession
import com.floribe2000.climbinggear.contract.account.UserInfo
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The session of an app that has its own tokens, which is the Android app.
 *
 * A missing network never signs the user out. Only the login server can end the session.
 *
 * @param fetchUser asks the server who is signed in; may throw an [ApiException]
 */
class TokenAuthSession(
    private val identityProvider: IdentityProvider,
    private val userStore: UserStore,
    private val fetchUser: suspend () -> UserInfo,
) : AuthSession,
    ApiSession,
    UserUpdates {
    private val mutableState = MutableStateFlow<AuthState>(AuthState.Starting)
    private val loginMutex = Mutex()

    override val state: StateFlow<AuthState> = mutableState.asStateFlow()

    /** Restores the session of the last run. Call it once, when the app starts. */
    suspend fun start() =
        loginMutex.withLock {
            val user = userStore.load()
            val isSignedIn = identityProvider.accessToken() != null
            // First of all show the user's own data, whatever happens to a login that is not finished yet.
            if (isSignedIn && user != null) mutableState.value = AuthState.SignedIn(user)
            val interrupted = identityProvider.resumeLogin()
            when {
                interrupted != null -> finishLogin(interrupted)
                !isSignedIn -> mutableState.value = AuthState.SignedOut()
                user == null -> loadUser()
            }
        }

    override suspend fun login() {
        // A second tap while the browser is opening must not start a second login.
        if (!loginMutex.tryLock()) return
        try {
            val current = mutableState.value
            // The last login may have worked, but the server did not answer afterwards.
            val hasUnusedLogin = current is AuthState.SignedOut && identityProvider.accessToken() != null
            finishLogin(if (hasUnusedLogin) LoginResult.SUCCESS else identityProvider.login())
        } finally {
            loginMutex.unlock()
        }
    }

    private suspend fun finishLogin(result: LoginResult) {
        when (result) {
            LoginResult.SUCCESS -> loadUser()
            LoginResult.CANCELLED -> showProblem(null)
            LoginResult.UNREACHABLE -> showProblem(LoginProblem.UNREACHABLE)
            LoginResult.FAILED -> showProblem(LoginProblem.FAILED)
        }
    }

    private suspend fun loadUser() {
        try {
            val user = fetchUser()
            userStore.save(user)
            mutableState.value = AuthState.SignedIn(user)
        } catch (failure: ApiException) {
            // After Unauthorized the tokens are of no use, so that the next attempt opens the browser again.
            if (failure is ApiException.Unauthorized) identityProvider.logout()
            val unreachable = failure is ApiException.Unreachable
            showProblem(if (unreachable) LoginProblem.UNREACHABLE else LoginProblem.FAILED)
        }
    }

    /** Somebody who only had to renew the session stays signed in and can try again. */
    private fun showProblem(problem: LoginProblem?) =
        mutableState.update { if (it is AuthState.SignedIn) it else AuthState.SignedOut(problem) }

    override suspend fun logout() = endSession(problem = null)

    /** Never stops halfway, because the screen that asked for it disappears together with the session. */
    private suspend fun endSession(problem: LoginProblem?) =
        withContext(NonCancellable) {
            identityProvider.logout()
            userStore.clear()
            mutableState.value = AuthState.SignedOut(problem)
        }

    /** If somebody else signed in to renew an expired session, the app changes to that user. */
    override fun onUserLoaded(user: UserInfo) {
        if (mutableState.value !is AuthState.SignedIn) return
        userStore.save(user)
        mutableState.value = AuthState.SignedIn(user)
    }

    override suspend fun accessToken(): String? = identityProvider.accessToken()

    override suspend fun renewAccessToken(rejected: String): String? =
        when (val renewal = identityProvider.renewAccessToken(rejected)) {
            is Renewal.Renewed -> {
                renewal.accessToken
            }

            Renewal.Unavailable -> {
                throw ApiException.Unreachable()
            }

            Renewal.SessionEnded -> {
                endSession(LoginProblem.SESSION_EXPIRED)
                null
            }
        }

    /** The server refused a fresh token. A new login may help, but it must not hide the data on the device. */
    override suspend fun onUnauthorized() =
        mutableState.update { if (it is AuthState.SignedIn) it.copy(sessionExpired = true) else it }
}
