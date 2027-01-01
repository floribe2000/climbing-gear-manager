@file:OptIn(ExperimentalWasmJsInterop::class)

package com.floribe2000.climbinggear.client.shell

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import com.floribe2000.climbinggear.client.core.navigation.Addresses
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.core.navigation.Page
import com.floribe2000.climbinggear.client.dashboard.api.DashboardRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemsRoute
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.browser.window
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

class BrowserHistorySpec :
    FunSpec({
        /** Starts the app at an address, without anything that the browser remembers. */
        suspend fun openedAt(
            address: String,
            state: String? = null,
            test: suspend (Navigator) -> Unit,
        ) = coroutineScope {
            window.history.replaceState(state?.toJsString(), "", window.location.pathname + address)
            val navigator = Navigator(mutableStateListOf(Page(DashboardRoute())), mutableStateListOf())
            val binding = launch { navigator.bindToBrowser(Addresses(allRoutes), USER) }
            try {
                eventually(5.seconds) { window.history.state?.toString() shouldBe navigator.addresses() }
                test(navigator)
            } finally {
                binding.cancelAndJoin()
            }
        }

        suspend fun Navigator.change(action: Navigator.() -> Unit) {
            action()
            // Compose does this in the app.
            Snapshot.sendApplyNotifications()
            eventually(5.seconds) { window.history.state?.toString() shouldBe addresses() }
        }

        suspend fun Navigator.awaitRoutes(vararg expected: Any) =
            eventually(5.seconds) { routes shouldContainExactly expected.toList() }

        test("back and forward of the browser show the same pages again") {
            openedAt("") { navigator ->
                window.location.hash shouldBe "#dashboard"
                navigator.change { open(ItemsRoute) }
                navigator.change { open(ItemRoute("1")) }
                window.location.hash shouldBe "#item/1"

                window.history.back()
                navigator.awaitRoutes(DashboardRoute(), ItemsRoute)
                window.location.hash shouldBe "#items"
                window.history.forward()
                navigator.awaitRoutes(DashboardRoute(), ItemsRoute, ItemRoute("1"))
            }
        }

        test("a bookmark opens above the start page") {
            openedAt("#item/1") { it.awaitRoutes(DashboardRoute(), ItemRoute("1")) }
            openedAt("#dashboard?status=CHECK_OVERDUE") { it.awaitRoutes(DashboardRoute("CHECK_OVERDUE")) }
            openedAt("#nowhere") { it.awaitRoutes(DashboardRoute()) }
        }

        test("loading the page again keeps all open pages") {
            openedAt("#item/1", state = stateOf(USER, "dashboard", "items", "item/1")) {
                it.awaitRoutes(DashboardRoute(), ItemsRoute, ItemRoute("1"))
            }
        }

        test("another user does not get the open pages, only the one in the address") {
            openedAt("#item/1", state = stateOf("u2", "dashboard", "edit-item?id=2", "item/1")) {
                it.awaitRoutes(DashboardRoute(), ItemRoute("1"))
            }
        }

        test("a history from before Navigation 3 does no harm") {
            openedAt(
                "#items",
                state = stateOf("dashboard?status=null", "items"),
            ) { it.awaitRoutes(DashboardRoute(), ItemsRoute) }
        }

        test("a typed address does not close an editor") {
            openedAt("") { navigator ->
                navigator.change { open(ItemEditorRoute("1")) }
                window.location.hash = "#dashboard"
                navigator.awaitRoutes(DashboardRoute(), ItemEditorRoute("1"), DashboardRoute())
                window.history.back()
                navigator.awaitRoutes(DashboardRoute(), ItemEditorRoute("1"))
            }
        }
    })

private const val USER = "u1"

private fun stateOf(vararg lines: String) = lines.joinToString("\n")

private fun Navigator.addresses() = stateOf(USER, *routes.map { Addresses(allRoutes).of(it) }.toTypedArray())
