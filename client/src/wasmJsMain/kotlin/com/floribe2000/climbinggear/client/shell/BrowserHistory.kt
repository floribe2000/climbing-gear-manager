@file:OptIn(ExperimentalWasmJsInterop::class)

package com.floribe2000.climbinggear.client.shell

import androidx.compose.runtime.snapshotFlow
import com.floribe2000.climbinggear.client.core.navigation.Addresses
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import kotlinx.browser.window
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.drop
import org.w3c.dom.PopStateEvent
import org.w3c.dom.events.Event

/**
 * Keeps the address bar and the history of the browser the same as the open pages, until the caller is cancelled.
 * Every entry of the history names all pages that were open, one address in each line.
 */
internal suspend fun Navigator.bindToBrowser(addresses: Addresses) {
    fun openPages() = routes.joinToString("\n") { addresses.of(it) }

    fun show(state: String?) {
        // Without a state, the address was typed in, bookmarked or loaded again.
        val lines = state?.lines() ?: listOf(window.location.hash.removePrefix("#"))
        val shown = lines.mapNotNull { addresses.routeOf(it) }
        if (shown.isEmpty()) return
        val isComplete = shown.first()::class == routes.first()::class
        restore(if (isComplete) shown else routes.take(1) + shown)
    }

    fun write(isNew: Boolean) {
        val address = window.location.pathname + "#" + addresses.of(current)
        if (isNew) {
            window.history.pushState(openPages().toJsString(), "", address)
        } else {
            window.history.replaceState(openPages().toJsString(), "", address)
        }
    }

    val onPopState: (Event) -> Unit = { event ->
        show((event as PopStateEvent).state?.toString())
        write(isNew = false)
    }
    show(window.history.state?.toString())
    write(isNew = false)
    window.addEventListener("popstate", onPopState)
    try {
        snapshotFlow { routes }.drop(1).collect {
            if (window.history.state?.toString() != openPages()) write(isNew = true)
        }
        awaitCancellation()
    } finally {
        window.removeEventListener("popstate", onPopState)
    }
}
