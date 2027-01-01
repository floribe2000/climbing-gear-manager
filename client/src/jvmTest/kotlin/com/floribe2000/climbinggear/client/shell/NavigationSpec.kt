package com.floribe2000.climbinggear.client.shell

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.floribe2000.climbinggear.client.core.navigation.Addresses
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.core.navigation.rememberNavigator
import com.floribe2000.climbinggear.client.dashboard.api.DashboardRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemsRoute
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private class Draft(
    val saved: SavedStateHandle,
) : ViewModel()

@OptIn(ExperimentalTestApi::class)
class NavigationSpec :
    FunSpec({
        test("addresses lead back to the same page") {
            val addresses = Addresses(allRoutes)
            mapOf(
                DashboardRoute() to "dashboard",
                DashboardRoute("CHECK_OVERDUE") to "dashboard?status=CHECK_OVERDUE",
                ItemsRoute to "items",
                ItemRoute("a b/ä&?") to "item/a%20b%2F%C3%A4%26%3F",
                ItemEditorRoute(copyOf = "1", clubId = "2") to "edit-item?copyOf=1&clubId=2",
            ).forEach { (route, address) ->
                addresses.of(route) shouldBe address
                addresses.routeOf(address) shouldBe route
            }
            listOf("", "nowhere", "item", "item/1/2", "item/%zz", "dashboard?x=1").map { addresses.routeOf(it) }
                .also { println("malformed: $it") }
        }

        test("pages and their drafts survive the end of the process") {
            var process by mutableIntStateOf(0)
            var isRunning by mutableStateOf(true)
            var saved: Map<String, List<Any?>>? = null
            lateinit var registry: SaveableStateRegistry
            lateinit var navigator: Navigator
            lateinit var draft: Draft
            runDesktopComposeUiTest {
                setContent {
                    if (isRunning) {
                        registry = remember { SaveableStateRegistry(saved) { true } }
                        val owner =
                            remember {
                                object : ViewModelStoreOwner {
                                    override val viewModelStore = ViewModelStore()
                                }
                            }
                        CompositionLocalProvider(
                            LocalSaveableStateRegistry provides registry,
                            LocalViewModelStoreOwner provides owner,
                        ) {
                            navigator = rememberNavigator(DashboardRoute(), allRoutes)
                            val graph =
                                entryProvider<NavKey> {
                                    entry<DashboardRoute> { BasicText("start") }
                                    entry<ItemsRoute> { BasicText("items") }
                                    entry<ItemEditorRoute> {
                                        draft = viewModel { Draft(createSavedStateHandle()) }
                                        val first = rememberSaveable { process }
                                        BasicText("opened in process $first, ${draft.saved.get<String>("text")}")
                                    }
                                }
                            NavDisplay(navigator.entries(graph), onBack = navigator::back)
                        }
                    }
                }
                runOnIdle { navigator.showMainPage(ItemsRoute) }
                runOnIdle { navigator.open(ItemEditorRoute("1")) }
                runOnIdle { draft.saved["text"] = "typed" }
                runOnIdle { saved = registry.performSave() }
                val before = draft
                runOnIdle { isRunning = false }
                runOnIdle {
                    process++
                    isRunning = true
                }
                waitForIdle()
                (draft === before) shouldBe false
                onNode(hasText("opened in process 0, typed")).assertExists()
                navigator.routes shouldBe listOf(DashboardRoute(), ItemsRoute, ItemEditorRoute("1"))
            }
        }
    })
