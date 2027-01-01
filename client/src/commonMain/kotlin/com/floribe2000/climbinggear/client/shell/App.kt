package com.floribe2000.climbinggear.client.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.floribe2000.climbinggear.client.account.api.AccountRoute
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.account.api.LoginScreen
import com.floribe2000.climbinggear.client.account.api.accountPages
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.clubs.api.KeepChosenInventory
import com.floribe2000.climbinggear.client.clubs.api.clubPages
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.core.navigation.rememberNavigator
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncNotice
import com.floribe2000.climbinggear.client.core.ui.GearTheme
import com.floribe2000.climbinggear.client.core.ui.systemInsets
import com.floribe2000.climbinggear.client.dashboard.api.DashboardRoute
import com.floribe2000.climbinggear.client.dashboard.api.dashboardPages
import com.floribe2000.climbinggear.client.gearconfig.api.gearConfigPages
import com.floribe2000.climbinggear.client.inspections.api.inspectionPages
import com.floribe2000.climbinggear.client.inventory.api.inventoryPages
import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_title
import com.floribe2000.climbinggear.client.resources.ic_account
import com.floribe2000.climbinggear.client.resources.sync_notice_overwrote
import com.floribe2000.climbinggear.client.resources.sync_notice_rejected
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.seconds

/**
 * Root of the user interface, shared by the Android and the web app.
 *
 * @param onNavigationReady lets the web app connect the navigation with the address bar
 */
@Composable
fun App(
    container: AppContainer,
    onNavigationReady: suspend (Navigator) -> Unit = {},
) {
    val authState by container.platform.session.state
        .collectAsStateWithLifecycle()
    val userSession by container.userSession.collectAsStateWithLifecycle()
    GearTheme {
        Surface(Modifier.fillMaxSize()) {
            val state = authState
            val session = userSession
            when {
                state is AuthState.SignedOut -> {
                    LoginScreen(state.problem, onLogin = container::login)
                }

                state is AuthState.SignedIn && session != null && session.user.id == state.user.id -> {
                    key(
                        session.user.id,
                        session.number,
                    ) { SignedInApp(session, container, state.sessionExpired, onNavigationReady) }
                }

                else -> {
                    Starting()
                }
            }
        }
    }
}

private val minWidthForRail = 600.dp

@Composable
private fun SignedInApp(
    session: UserSession,
    container: AppContainer,
    sessionExpired: Boolean,
    onNavigationReady: suspend (Navigator) -> Unit,
) {
    val engine = session.syncEngine
    val sync by engine.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    // Another device may have changed something while this app was in the background, and leaving the app is the last
    // chance to send changes before the system stops it.
    LifecycleResumeEffect(engine) {
        engine.requestSync()
        onPauseOrDispose { engine.requestSync() }
    }
    SyncNotices(engine, snackbars)
    WithSession(session) {
        KeepChosenInventory()
        val navigation = rememberNavigator(DashboardRoute(), allRoutes)
        Column(Modifier.fillMaxSize()) {
            // The banner and the main navigation already keep their distance from the navigation bar of the system.
            val hasBanner = sessionExpired || sync.problem != null
            val currentPage = navigation.current
            val hasMainNavigation = mainPages.any { it.isShown(currentPage) }
            val isWide = LocalWindowInfo.current.containerDpSize.width >= minWidthForRail
            val hasBar = hasMainNavigation && !isWide
            val hasRail = hasMainNavigation && isWide
            val insets = if (hasBanner || hasBar) systemBarBelow() else WindowInsets(0)
            Row(Modifier.weight(1f).consumeWindowInsets(insets)) {
                if (hasRail) MainNavigationRail(navigation, currentPage)
                val sideInsets = if (hasRail) systemInsets(WindowInsetsSides.Start) else WindowInsets(0)
                Box(Modifier.weight(1f).consumeWindowInsets(sideInsets)) {
                    val pages =
                        remember(navigation, container) {
                            val accountButton =
                                @Composable { AccountButton(sync.rejectedChanges) { navigation.open(AccountRoute) } }
                            entryProvider<NavKey> {
                                dashboardPages(navigation, actions = accountButton)
                                inventoryPages(navigation, listActions = accountButton)
                                inspectionPages(navigation, listActions = accountButton)
                                accountPages(navigation, container.platform.versionName)
                                clubPages(navigation)
                                gearConfigPages(navigation)
                            }
                        }
                    NavDisplay(navigation.entries(pages), onBack = navigation::back)
                    SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
                }
            }
            if (hasBar) {
                MainNavigation(
                    navigation,
                    currentPage,
                    insets =
                        if (hasBanner) {
                            NavigationBarDefaults.windowInsets.only(WindowInsetsSides.Horizontal)
                        } else {
                            NavigationBarDefaults.windowInsets
                        },
                )
            }
            SyncBanner(
                sync = sync,
                sessionExpired = sessionExpired,
                onlineOnly = container.platform.syncPolicy.onlineOnly,
                onLogin = container::login,
                onRetry = engine::requestSync,
            )
        }
        LaunchedEffect(navigation) { onNavigationReady(navigation) }
        OpenRequestedPage(container, navigation)
    }
}

/** Opens what the user has touched outside the app. */
@Composable
private fun OpenRequestedPage(
    container: AppContainer,
    navigation: Navigator,
) {
    val inventories = koinInject<Inventories>()
    LaunchedEffect(navigation) {
        container.requestedPage.filterNotNull().collect { page ->
            if (page is ReminderTarget.Dashboard) {
                inventories.choose(page.clubId)
                // The clubs are empty until they are loaded. The user may also have left the club in the meantime.
                withTimeoutOrNull(longestLoading) { inventories.chosen.first { it.clubId == page.clubId } }
            }
            navigation.open(page)
            container.onPageOpened(page)
        }
    }
}

private val longestLoading = 2.seconds

/** Not the sides, because in landscape the buttons of the system can be there. */
@Composable
private fun systemBarBelow() = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)

@Composable
private fun WithSession(
    session: UserSession,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalViewModelStoreOwner provides session) {
        KoinIsolatedContext(session.koin, content)
    }
}

@Composable
private fun SyncNotices(
    engine: SyncEngine,
    snackbars: SnackbarHostState,
) {
    LaunchedEffect(engine) {
        engine.notices.collect { notice ->
            val text =
                when (notice) {
                    SyncNotice.OVERWROTE_NEWER -> Res.string.sync_notice_overwrote
                    SyncNotice.CHANGE_REJECTED -> Res.string.sync_notice_rejected
                }
            snackbars.showSnackbar(getString(text))
        }
    }
}

@Composable
private fun AccountButton(
    rejectedChanges: Int,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (rejectedChanges > 0) Badge { Text(rejectedChanges.toString()) } }) {
            Icon(painterResource(Res.drawable.ic_account), stringResource(Res.string.account_title))
        }
    }
}

@Composable
private fun Starting() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}
