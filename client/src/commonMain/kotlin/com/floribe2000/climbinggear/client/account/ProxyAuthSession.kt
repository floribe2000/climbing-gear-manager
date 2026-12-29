package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.account.api.LoginProblem
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.client.core.net.ApiSession
import com.floribe2000.climbinggear.contract.account.UserInfo
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The address bar of the browser. */
interface BrowserLocation {
    /** Address of the page including the fragment. */
    val href: String

    /** For example `https://gear.floribe2000.com`. */
    val origin: String

    fun navigateTo(url: String)

    fun reload()
}

/**
 * The session of the web app.
 *
 * A proxy in front of the server keeps the session in a cookie and adds the token to every request, so this code never
 * sees a token. Signing in and out means visiting pages of the proxy, which reloads the app.
 *
 * @param issuer address of the Keycloak realm
 * @param fetchUser asks the server who is signed in; may throw an [ApiException]
 */
class ProxyAuthSession(
    private val location: BrowserLocation,
    private val issuer: String,
    private val fetchUser: suspend () -> UserInfo,
) : AuthSession,
    ApiSession,
    UserUpdates {
    private val mutableState = MutableStateFlow<AuthState>(AuthState.Starting)

    override val state: StateFlow<AuthState> = mutableState.asStateFlow()

    /** Finds out who is signed in. Call it once, when the app starts. */
    suspend fun start() = loadUser(ifSignedOut = { mutableState.value = AuthState.SignedOut() })

    override suspend fun login() =
        if (mutableState.value is AuthState.SignedIn) openLogin() else loadUser(ifSignedOut = ::openLogin)

    private suspend fun loadUser(ifSignedOut: () -> Unit) {
        try {
            mutableState.value = AuthState.SignedIn(fetchUser())
        } catch (_: ApiException.Unauthorized) {
            ifSignedOut()
        } catch (_: ApiException.Unreachable) {
            mutableState.value = AuthState.SignedOut(LoginProblem.UNREACHABLE)
        } catch (_: ApiException.Failed) {
            mutableState.value = AuthState.SignedOut(LoginProblem.FAILED)
        }
    }

    private fun openLogin() = location.navigateTo("/oauth2/start?rd=" + location.href.encodeURLParameter())

    override suspend fun logout() {
        val home = (location.origin + "/").encodeURLParameter()
        val endSession =
            "$issuer/protocol/openid-connect/logout?client_id=$CLIENT_ID&post_logout_redirect_uri=$home"
        location.navigateTo("/oauth2/sign_out?rd=" + endSession.encodeURLParameter())
    }

    override fun onUserLoaded(user: UserInfo) {
        val current = mutableState.value
        // Somebody else signed in from another tab. Nothing of the previous user may stay visible.
        if (current is AuthState.SignedIn && current.user.id != user.id) return location.reload()
        mutableState.value = AuthState.SignedIn(user)
    }

    override suspend fun accessToken(): String? = null

    override suspend fun renewAccessToken(rejected: String): String? = null

    override suspend fun onUnauthorized() =
        mutableState.update { if (it is AuthState.SignedIn) it.copy(sessionExpired = true) else it }

    private companion object {
        const val CLIENT_ID = "gear-web"
    }
}
