@file:OptIn(ExperimentalWasmJsInterop::class)

package com.floribe2000.climbinggear.client.shell

import androidx.compose.runtime.snapshotFlow
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.core.navigation.Addresses
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import kotlinx.browser.window
import org.w3c.dom.PopStateEvent
import org.w3c.dom.events.Event

/**
 * Keeps the address bar and the history of the browser the same as the open pages, until the caller is cancelled.
 * Every entry of the history names all pages that were open, with one address in each line below the id of the user.
 *
 * Navigation 3 does not offer this yet, see https://youtrack.jetbrains.com/issue/CMP-8924.
 */
internal suspend fun Navigator.bindToBrowser(
    addresses: Addresses,
    userId: String,
) {
    val history = BrowserHistory(this, addresses, userId)
    history.show(window.history.state)
    history.write(isNew = false)
    val onPopState: (Event) -> Unit = { event ->
        history.show((event as PopStateEvent).state)
        history.write(isNew = false)
    }
    window.addEventListener("popstate", onPopState)
    try {
        // Nothing is new if the pages came from the history.
        snapshotFlow { routes }.collect { if (!history.isUpToDate) history.write(isNew = true) }
    } finally {
        window.removeEventListener("popstate", onPopState)
    }
}

private class BrowserHistory(
    private val navigator: Navigator,
    private val addresses: Addresses,
    private val userId: String,
) {
    private val state get() = (listOf(userId) + navigator.routes.map { addresses.of(it) }).joinToString("\n")

    val isUpToDate get() = window.history.state?.toString() == state

    fun write(isNew: Boolean) {
        val address = window.location.pathname + "#" + addresses.of(navigator.current)
        if (isNew) {
            window.history.pushState(state.toJsString(), "", address)
        } else {
            window.history.replaceState(state.toJsString(), "", address)
        }
    }

    /** @param state of an entry of the history. An address that somebody typed in or had bookmarked has none. */
    fun show(state: JsAny?) {
        val lines = state?.toString()?.lines().orEmpty()
        val written = lines.drop(1).mapNotNull { addresses.routeOf(it) }
        // Nothing of a user who signed out may come back for the next one.
        if (lines.firstOrNull() == userId && written.firstOrNull().isStartPage()) {
            navigator.restore(written)
        } else {
            addresses.routeOf(window.location.hash.removePrefix("#"))?.let { showTyped(it) }
        }
    }

    private fun showTyped(route: NavKey) {
        when {
            route == navigator.current -> Unit

            navigator.routes.size == 1 && route.isStartPage() -> navigator.restore(listOf(route))

            // Above the open page, because that can be an editor with changes that were not saved.
            else -> navigator.open(route)
        }
    }

    private fun NavKey?.isStartPage() = this != null && this::class == navigator.routes.first()::class
}
