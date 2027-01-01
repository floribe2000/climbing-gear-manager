package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.account.UserUpdates
import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.export.FileSharing
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.inventory.api.ItemsRoute
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.reminders.ReminderPlatform
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

internal class FakeAuthSession(
    signedIn: Boolean,
    private val user: UserInfo = testUser,
) : AuthSession,
    UserUpdates {
    override val state =
        MutableStateFlow<AuthState>(if (signedIn) AuthState.SignedIn(user) else AuthState.SignedOut())

    override suspend fun login() {
        state.value = AuthState.SignedIn(user)
    }

    override suspend fun logout() {
        state.value = AuthState.SignedOut()
    }

    override fun onUserLoaded(user: UserInfo) = Unit
}

internal fun platform(
    server: FakeServer,
    session: FakeAuthSession,
    onlineOnly: Boolean = true,
    files: FileSharing = FileSharing { },
    reminders: ReminderPlatform? = null,
) = AppPlatform(
    session = session,
    userUpdates = session,
    api = server.api,
    syncPolicy = if (onlineOnly) SyncPolicy.onlineOnly else SyncPolicy.offlineCapable,
    networkAvailable = emptyFlow(),
    versionName = "1.0.0",
    versionCode = 1,
    files = files,
    reminders = reminders,
    openDatabase = { openDatabase() },
)

/** Runs [test] in a window with the whole app. Afterwards everything is closed again. */
@OptIn(ExperimentalTestApi::class)
internal fun appTest(
    server: FakeServer = FakeServer(),
    signedIn: Boolean = true,
    onlineOnly: Boolean = true,
    openedRoute: NavKey? = ItemsRoute,
    user: UserInfo = testUser,
    files: FileSharing = FileSharing { },
    windowWidth: Int = PHONE_WIDTH,
    reminders: ReminderPlatform? = null,
    onCreated: (AppContainer) -> Unit = {},
    onNavigation: (Navigator) -> Unit = {},
    test: suspend ComposeUiTest.(FakeAuthSession) -> Unit,
) {
    server.put(Material.ENTITY, Material.serializer(), material())
    val scope = CoroutineScope(Job() + Dispatchers.Main)
    val session = FakeAuthSession(signedIn, user)
    val container = AppContainer(platform(server, session, onlineOnly, files, reminders), scope)
    onCreated(container)
    try {
        runDesktopComposeUiTest(windowWidth, WINDOW_HEIGHT) {
            setContent {
                App(
                    container,
                    onNavigationReady = {
                        onNavigation(it)
                        openedRoute?.let(it::open)
                    },
                )
            }
            test(session)
        }
    } finally {
        runBlocking(Dispatchers.Main) { container.userSession.value?.close() }
        scope.cancel()
    }
}

/** One item of the user, and one of a club that the user belongs to. */
internal fun serverWithClub() =
    FakeServer().apply {
        put(gearItem("i1", tagId = "M1"))
        addClub("club", name = "Alpine club")
        put(gearItem("i2", tagId = "S1", owner = OwnerRef.club("club")))
        join("club")
    }

internal const val TIMEOUT = 5_000L
internal const val PHONE_WIDTH = 420
internal const val WIDE_WINDOW = 1280
internal const val WINDOW_HEIGHT = 900

internal fun text(
    resource: StringResource,
    vararg arguments: Any,
) = runBlocking { getString(resource, *arguments) }

internal fun button(label: StringResource) = hasText(text(label)) and hasClickAction()

/** An entry of the main navigation. */
internal fun tab(label: StringResource) = hasText(text(label)) and isSelectable()

internal fun field(
    label: StringResource,
    vararg arguments: Any,
) = hasText(text(label, *arguments)) and hasSetTextAction()

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.click(matcher: SemanticsMatcher) {
    val enabled = matcher and isEnabled()
    waitUntilAtLeastOneExists(enabled, TIMEOUT)
    // Not performClick, because that misses buttons that are scrolled out of sight.
    onAllNodes(enabled).onFirst().performSemanticsAction(SemanticsActions.OnClick)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.type(
    matcher: SemanticsMatcher,
    text: String,
) {
    waitUntilAtLeastOneExists(matcher, TIMEOUT)
    onNode(matcher).performTextInput(text)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.choose(
    field: StringResource,
    option: String,
) {
    click(hasText(text(field)) and hasClickAction())
    click(hasText(option) and hasClickAction())
}
