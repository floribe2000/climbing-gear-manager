package com.floribe2000.climbinggear.client.shell

import androidx.compose.runtime.Composable
import androidx.navigation.ExperimentalBrowserHistoryApi
import androidx.navigation.NavHostController
import androidx.navigation.bindToBrowserNavigation
import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.account.ProxyAuthSession
import com.floribe2000.climbinggear.client.account.WindowLocation
import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.net.networkAvailable
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.w3c.dom.BeforeUnloadEvent

private val log = Logger.withTag("navigation")

/** Puts the app together for the browser. */
@OptIn(ExperimentalBrowserHistoryApi::class)
class WebApp(
    config: AppConfig,
    versionName: String,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val session: ProxyAuthSession =
        ProxyAuthSession(WindowLocation(), config.issuer, fetchUser = { api.me().user })
    private val api: ApiClient = ApiClient(HttpClient(Js), config.serverUrl, session)

    val container =
        AppContainer(
            platform =
                AppPlatform(
                    session = session,
                    userUpdates = session,
                    api = api,
                    syncPolicy = SyncPolicy.onlineOnly,
                    networkAvailable = networkAvailable(),
                    versionName = versionName,
                    versionCode = null,
                    openDatabase = { openDatabase() },
                ),
            scope = scope,
        )

    @Composable
    fun Content() =
        App(
            container,
            onNavigationReady = { navigation ->
                document.getElementById("loading")?.remove()
                navigation.openRouteFromAddress()
                navigation.bindToBrowserNavigation()
            },
        )

    /** Opens the page that the user had bookmarked or loaded again. */
    private fun NavHostController.openRouteFromAddress() {
        val route = decodeURIComponent(window.location.hash.removePrefix("#"))
        if (route.isEmpty() || route == currentDestination?.route) return
        try {
            navigate(route)
        } catch (unknown: IllegalArgumentException) {
            log.i { "The address leads nowhere: ${unknown::class.simpleName}" }
        }
    }

    init {
        scope.launch { session.start() }
        warnAboutUnsentChanges()
    }

    /** Nothing is stored in the browser, so a change that has not been sent is lost when the page is closed. */
    private fun warnAboutUnsentChanges() {
        window.addEventListener("beforeunload") { event ->
            val pendingChanges =
                container.userSession.value
                    ?.syncEngine
                    ?.state
                    ?.value
                    ?.pendingChanges ?: 0
            if (pendingChanges > 0) {
                event.preventDefault()
                (event as BeforeUnloadEvent).returnValue = "unsaved"
            }
        }
    }
}

private external fun decodeURIComponent(text: String): String
