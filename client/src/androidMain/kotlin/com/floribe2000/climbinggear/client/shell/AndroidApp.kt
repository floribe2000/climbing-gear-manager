package com.floribe2000.climbinggear.client.shell

import android.content.Context
import androidx.activity.ComponentActivity
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.floribe2000.climbinggear.client.account.OidcIdentityProvider
import com.floribe2000.climbinggear.client.account.PreferencesUserStore
import com.floribe2000.climbinggear.client.account.TokenAuthSession
import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.net.networkAvailable
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.export.ShareSheet
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Puts the app together for Android. Create one instance per process, in `Application`. */
class AndroidApp(
    context: Context,
    config: AppConfig,
    versionName: String,
    versionCode: Int,
    isDebuggable: Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val identityProvider = OidcIdentityProvider(context, config.issuer, scope)
    private val session: TokenAuthSession =
        TokenAuthSession(identityProvider, PreferencesUserStore(context), fetchUser = { api.me().user })
    private val api: ApiClient = ApiClient(HttpClient(OkHttp), config.serverUrl, session)

    val container =
        AppContainer(
            platform =
                AppPlatform(
                    session = session,
                    userUpdates = session,
                    api = api,
                    syncPolicy = SyncPolicy.offlineCapable,
                    networkAvailable = networkAvailable(context),
                    versionName = versionName,
                    versionCode = versionCode,
                    files = ShareSheet(context),
                    openDatabase = { userId -> openDatabase(context, userId) },
                ),
            scope = scope,
        )

    /** See [OidcIdentityProvider.isBrowserOpen]. */
    val expectsActivityResult: Boolean get() = identityProvider.isBrowserOpen

    init {
        Logger.setMinSeverity(if (isDebuggable) Severity.Debug else Severity.Warn)
        scope.launch { session.start() }
    }

    /** Call it in `onCreate` of the activity. */
    fun attach(activity: ComponentActivity) = identityProvider.attach(activity)
}
