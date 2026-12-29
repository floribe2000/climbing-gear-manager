package com.floribe2000.climbinggear.client.account

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.publicvalue.multiplatform.oidc.ExperimentalOpenIdConnect
import org.publicvalue.multiplatform.oidc.OpenIdConnectClient
import org.publicvalue.multiplatform.oidc.OpenIdConnectException
import org.publicvalue.multiplatform.oidc.appsupport.AndroidCodeAuthFlowFactory
import org.publicvalue.multiplatform.oidc.tokenstore.AndroidDataStoreSettingsStore
import org.publicvalue.multiplatform.oidc.tokenstore.SettingsTokenStore
import org.publicvalue.multiplatform.oidc.types.CodeChallengeMethod
import org.publicvalue.multiplatform.oidc.types.remote.AccessTokenResponse
import org.publicvalue.multiplatform.oidc.types.remote.ErrorResponse

private val log = Logger.withTag("account")

/**
 * Login with Keycloak's page in a browser tab. The tokens are encrypted with a key from Android's key store.
 *
 * @param issuer address of the Keycloak realm
 * @param scope lives as long as the app
 */
@OptIn(ExperimentalOpenIdConnect::class)
class OidcIdentityProvider(
    context: Context,
    issuer: String,
    private val scope: CoroutineScope,
) : IdentityProvider {
    private val client =
        OpenIdConnectClient(discoveryUri = "$issuer/.well-known/openid-configuration") {
            clientId = "gear-app"
            scope = "openid profile email"
            codeChallengeMethod = CodeChallengeMethod.S256
            redirectUri = REDIRECT_URI
            postLogoutRedirectUri = REDIRECT_URI
        }
    private val tokens = SettingsTokenStore(AndroidDataStoreSettingsStore(context.applicationContext))
    private val flowFactory = AndroidCodeAuthFlowFactory()
    private val activityReady = CompletableDeferred<Unit>()
    private val renewalMutex = Mutex()

    /**
     * Whether the result of the browser belongs to a login of this process.
     *
     * If Android ended the app while the browser was open, the result arrives in the next process. The library would
     * keep it and hand it to the next login, which then fails before the user has seen the login page. So the activity
     * must drop such a result; [resumeLogin] does not need it.
     */
    var isBrowserOpen = false
        private set

    /** Call it in `onCreate` of the activity, which the library needs to open the browser and to get the answer. */
    fun attach(activity: ComponentActivity) {
        flowFactory.registerActivity(activity)
        // The library is only ready after its own observer has been called, which is after `onCreate` has returned.
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onCreate(owner: LifecycleOwner) {
                    activityReady.complete(Unit)
                }
            },
        )
    }

    override suspend fun accessToken(): String? = tokens.getAccessToken()

    override suspend fun login(): LoginResult =
        attempt {
            activityReady.await()
            val flow = flowFactory.createAuthFlow(client)
            isBrowserOpen = true
            try {
                flow.startLogin()
            } finally {
                isBrowserOpen = false
            }
            flow.continueLogin()
        }

    override suspend fun resumeLogin(): LoginResult? {
        activityReady.await()
        val flow = flowFactory.createAuthFlow(client)
        return if (flow.canContinueLogin()) attempt { flow.continueLogin() } else null
    }

    private suspend fun attempt(getTokens: suspend () -> AccessTokenResponse): LoginResult =
        try {
            tokens.saveTokens(getTokens())
            LoginResult.SUCCESS
        } catch (_: OpenIdConnectException.AuthenticationCancelled) {
            LoginResult.CANCELLED
        } catch (failure: OpenIdConnectException) {
            log.w { "Login failed: ${failure::class.simpleName}" }
            if (failure.isRefusal) LoginResult.FAILED else LoginResult.UNREACHABLE
        }

    override suspend fun renewAccessToken(rejected: String): Renewal =
        renewalMutex.withLock {
            val stored = tokens.getTokenResponse() ?: return Renewal.SessionEnded
            // Another coroutine was faster.
            if (stored.access_token != rejected) return Renewal.Renewed(stored.access_token)
            val refreshToken = stored.refresh_token ?: return Renewal.SessionEnded
            try {
                val renewed = client.refreshToken(refreshToken)
                // The user signed out in the meantime, and these tokens would sign them in again.
                if (tokens.getRefreshToken() != refreshToken) return Renewal.Unavailable
                tokens.saveTokens(
                    renewed.copy(
                        refresh_token = renewed.refresh_token ?: refreshToken,
                        id_token = renewed.id_token ?: stored.id_token,
                    ),
                )
                Renewal.Renewed(renewed.access_token)
            } catch (failure: OpenIdConnectException) {
                log.w { "Renewing the token failed: ${failure::class.simpleName}" }
                if (failure.isInvalidGrant) Renewal.SessionEnded else Renewal.Unavailable
            }
        }

    override suspend fun logout() {
        val idToken = tokens.getIdToken()
        tokens.removeTokens()
        if (idToken != null) scope.launch { endSession(idToken) }
    }

    /** Without this, the browser would sign the same user in again without asking. */
    private suspend fun endSession(idToken: String) =
        try {
            client.discover()
            client.endSession(idToken)
        } catch (failure: OpenIdConnectException) {
            log.w { "The session at the login server could not be ended: ${failure::class.simpleName}" }
        }

    private val OpenIdConnectException.isInvalidGrant
        get() =
            this is OpenIdConnectException.UnsuccessfulTokenRequest &&
                errorResponse?.error == ErrorResponse.Error.invalid_grant

    /** The login server has answered, but not with tokens. Everything else is a problem of the connection. */
    private val OpenIdConnectException.isRefusal
        get() =
            this is OpenIdConnectException.UnsuccessfulTokenRequest ||
                this is OpenIdConnectException.AuthenticationFailure

    private companion object {
        const val REDIRECT_URI = "climbinggear://auth"
    }
}
