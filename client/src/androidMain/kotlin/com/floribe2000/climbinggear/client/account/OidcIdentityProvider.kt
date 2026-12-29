package com.floribe2000.climbinggear.client.account

import android.content.Context
import androidx.activity.ComponentActivity
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.publicvalue.multiplatform.oidc.ExperimentalOpenIdConnect
import org.publicvalue.multiplatform.oidc.OpenIdConnectClient
import org.publicvalue.multiplatform.oidc.OpenIdConnectException
import org.publicvalue.multiplatform.oidc.appsupport.AndroidCodeAuthFlowFactory
import org.publicvalue.multiplatform.oidc.tokenstore.AndroidDataStoreSettingsStore
import org.publicvalue.multiplatform.oidc.tokenstore.SettingsTokenStore
import org.publicvalue.multiplatform.oidc.types.CodeChallengeMethod
import org.publicvalue.multiplatform.oidc.types.remote.AccessTokenResponse
import org.publicvalue.multiplatform.oidc.types.remote.ErrorResponse
import kotlin.time.Duration.Companion.seconds

private val log = Logger.withTag("account")

/**
 * Login with Keycloak's page in a browser tab. The tokens are encrypted with a key from Android's key store.
 *
 * @param issuer address of the Keycloak realm
 */
@OptIn(ExperimentalOpenIdConnect::class)
class OidcIdentityProvider(
    context: Context,
    issuer: String,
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

    /** Call it in `onCreate` of the activity, which the library needs to open the browser and to get the answer. */
    fun attach(activity: ComponentActivity) {
        flowFactory.registerActivity(activity)
        activityReady.complete(Unit)
    }

    override suspend fun accessToken(): String? = tokens.getAccessToken()

    override suspend fun login(): LoginResult =
        attempt {
            activityReady.await()
            flowFactory.createAuthFlow(client).getAccessToken()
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
        if (idToken == null) return
        // Without this, the browser would sign the same user in again without asking.
        withTimeoutOrNull(logoutTimeout) {
            try {
                client.discover()
                client.endSession(idToken)
            } catch (failure: OpenIdConnectException) {
                log.w { "The session at the login server could not be ended: ${failure::class.simpleName}" }
            }
        }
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
        val logoutTimeout = 10.seconds
    }
}
