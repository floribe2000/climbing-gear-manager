package com.floribe2000.climbinggear.client.shell

import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Lives as long as the app and keeps the [UserSession] that fits the signed-in user. */
class AppContainer(
    val platform: AppPlatform,
    private val scope: CoroutineScope,
) {
    private var sessions = 0
    private val currentSession = MutableStateFlow<UserSession?>(null)
    private val currentRequest = MutableStateFlow<ReminderTarget?>(null)

    /** Null while nobody is signed in. */
    val userSession: StateFlow<UserSession?> = currentSession.asStateFlow()

    init {
        scope.launch {
            platform.session.state
                .map { (it as? AuthState.SignedIn)?.user }
                .distinctUntilChangedBy { it?.id }
                .collect { user ->
                    val previous = currentSession.value
                    currentSession.value = null
                    // First the old one, because the same user may come back and needs the same database file.
                    if (previous != null) {
                        previous.close()
                        currentRequest.value = null
                        platform.reminders?.forgetEverything()
                    }
                    currentSession.value = user?.let { UserSession(it, number = ++sessions, platform) }
                }
        }
    }

    /** The page that a touched reminder leads to, until it has been opened. That can take a login. */
    val requestedPage: StateFlow<ReminderTarget?> = currentRequest.asStateFlow()

    /** @param address see [ReminderTarget.address]. Does nothing if it leads nowhere. */
    fun open(address: String) {
        ReminderTarget.parse(address)?.let { currentRequest.value = it }
    }

    fun onPageOpened(page: ReminderTarget) {
        currentRequest.compareAndSet(page, null)
    }

    fun login() {
        scope.launch {
            platform.session.login()
            userSession.value?.syncEngine?.requestSync()
        }
    }
}
