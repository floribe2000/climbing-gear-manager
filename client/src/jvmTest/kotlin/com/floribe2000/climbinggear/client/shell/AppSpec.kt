package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.account.UserUpdates
import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.export.FileSharing
import com.floribe2000.climbinggear.client.export.SharedFile
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.inspections.api.InspectionDates
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemsRoute
import com.floribe2000.climbinggear.client.inventory.api.KitEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.KitRoute
import com.floribe2000.climbinggear.client.inventory.api.KitsRoute
import com.floribe2000.climbinggear.client.kit
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_login
import com.floribe2000.climbinggear.client.resources.account_logout
import com.floribe2000.climbinggear.client.resources.account_title
import com.floribe2000.climbinggear.client.resources.core_all
import com.floribe2000.climbinggear.client.resources.core_back
import com.floribe2000.climbinggear.client.resources.core_delete
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.dashboard_add
import com.floribe2000.climbinggear.client.resources.dashboard_all_fine
import com.floribe2000.climbinggear.client.resources.dashboard_incomplete
import com.floribe2000.climbinggear.client.resources.dashboard_none_in_use
import com.floribe2000.climbinggear.client.resources.dashboard_show_all
import com.floribe2000.climbinggear.client.resources.dashboard_title
import com.floribe2000.climbinggear.client.resources.export_action
import com.floribe2000.climbinggear.client.resources.export_failed
import com.floribe2000.climbinggear.client.resources.inspections_check_action
import com.floribe2000.climbinggear.client.resources.inspections_outcome_pass
import com.floribe2000.climbinggear.client.resources.inventory_add
import com.floribe2000.climbinggear.client.resources.inventory_attribute_rope_diameter
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_category_quickdraw
import com.floribe2000.climbinggear.client.resources.inventory_category_rope
import com.floribe2000.climbinggear.client.resources.inventory_choose
import com.floribe2000.climbinggear.client.resources.inventory_condition
import com.floribe2000.climbinggear.client.resources.inventory_condition_retired
import com.floribe2000.climbinggear.client.resources.inventory_copy
import com.floribe2000.climbinggear.client.resources.inventory_count
import com.floribe2000.climbinggear.client.resources.inventory_count_result
import com.floribe2000.climbinggear.client.resources.inventory_delete_title
import com.floribe2000.climbinggear.client.resources.inventory_discard_action
import com.floribe2000.climbinggear.client.resources.inventory_edit
import com.floribe2000.climbinggear.client.resources.inventory_empty
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.client.resources.inventory_group_by_model
import com.floribe2000.climbinggear.client.resources.inventory_group_title
import com.floribe2000.climbinggear.client.resources.inventory_items_title
import com.floribe2000.climbinggear.client.resources.inventory_kit
import com.floribe2000.climbinggear.client.resources.inventory_kit_add
import com.floribe2000.climbinggear.client.resources.inventory_kit_delete_title
import com.floribe2000.climbinggear.client.resources.inventory_kit_name
import com.floribe2000.climbinggear.client.resources.inventory_kit_not_found
import com.floribe2000.climbinggear.client.resources.inventory_kit_select_shown
import com.floribe2000.climbinggear.client.resources.inventory_kits_empty
import com.floribe2000.climbinggear.client.resources.inventory_kits_title
import com.floribe2000.climbinggear.client.resources.inventory_material
import com.floribe2000.climbinggear.client.resources.inventory_model
import com.floribe2000.climbinggear.client.resources.inventory_retired_reason
import com.floribe2000.climbinggear.client.resources.inventory_search
import com.floribe2000.climbinggear.client.resources.inventory_status_do_not_use
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicate
import com.floribe2000.climbinggear.client.resources.inventory_tag_id
import com.floribe2000.climbinggear.client.resources.sync_changes_paused
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.export.GearExport
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.types.shouldNotBeSameInstanceAs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import kotlin.time.Clock

private class FakeAuthSession(
    signedIn: Boolean,
) : AuthSession,
    UserUpdates {
    override val state =
        MutableStateFlow<AuthState>(if (signedIn) AuthState.SignedIn(testUser) else AuthState.SignedOut())

    override suspend fun login() {
        state.value = AuthState.SignedIn(testUser)
    }

    override suspend fun logout() {
        state.value = AuthState.SignedOut()
    }

    override fun onUserLoaded(user: UserInfo) = Unit
}

/** Clicks through the whole app, with a simulated server. */
@OptIn(ExperimentalTestApi::class)
class AppSpec :
    FunSpec({
        fun platform(
            server: FakeServer,
            session: FakeAuthSession,
            onlineOnly: Boolean = true,
            files: FileSharing = FileSharing { },
        ) = AppPlatform(
            session = session,
            userUpdates = session,
            api = server.api,
            syncPolicy = if (onlineOnly) SyncPolicy.onlineOnly else SyncPolicy.offlineCapable,
            networkAvailable = emptyFlow(),
            versionName = "1.0.0",
            versionCode = 1,
            files = files,
            openDatabase = { openDatabase() },
        )

        fun appTest(
            server: FakeServer = FakeServer(),
            signedIn: Boolean = true,
            onlineOnly: Boolean = true,
            openedRoute: Any? = ItemsRoute,
            files: FileSharing = FileSharing { },
            windowWidth: Int = PHONE_WIDTH,
            test: suspend ComposeUiTest.(FakeAuthSession) -> Unit,
        ) {
            server.put(Material.ENTITY, Material.serializer(), material())
            val scope = CoroutineScope(Job() + Dispatchers.Main)
            val session = FakeAuthSession(signedIn)
            val container = AppContainer(platform(server, session, onlineOnly, files), scope)
            try {
                runDesktopComposeUiTest(windowWidth, WINDOW_HEIGHT) {
                    setContent { App(container, onNavigationReady = { openedRoute?.let(it::navigate) }) }
                    test(session)
                }
            } finally {
                runBlocking(Dispatchers.Main) { container.userSession.value?.close() }
                scope.cancel()
            }
        }

        test("a user can sign in, add an item, check it and sign out") {
            val server = FakeServer()
            appTest(server, signedIn = false, openedRoute = null) {
                click(button(Res.string.account_login))
                click(button(Res.string.dashboard_add))
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_error_required)), TIMEOUT)
                type(field(Res.string.inventory_tag_id), "a 12")
                choose(Res.string.inventory_category, text(Res.string.inventory_category_rope))
                choose(Res.string.inventory_material, material().name)
                click(button(Res.string.core_save))

                click(hasText("A 12"))
                click(button(Res.string.inspections_check_action))
                click(button(Res.string.inspections_check_action) and hasAnyAncestor(isDialog()))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_outcome_pass), substring = true), TIMEOUT)

                waitUntil(timeoutMillis = TIMEOUT) { server.pushed.size == 2 }
                val item =
                    server
                        .item(
                            server.pushed
                                .first()
                                .single()
                                .recordId,
                        ).shouldNotBeNull()
                item.tagId shouldBe "A 12"
                item.category shouldBe Category.ROPE
                item.lastInspectionDate.shouldNotBeNull()

                click(hasContentDescription(text(Res.string.core_back)))
                click(hasContentDescription(text(Res.string.account_title)))
                click(button(Res.string.account_logout))
                waitUntilAtLeastOneExists(button(Res.string.account_login), TIMEOUT)
            }
        }

        test("typed text appears immediately, also if it is typed quickly") {
            appTest {
                click(hasContentDescription(text(Res.string.inventory_add)))
                val tag = field(Res.string.inventory_tag_id)
                waitUntilAtLeastOneExists(tag, TIMEOUT)

                "ABC123".forEach { onNode(tag).performTextInput(it.toString()) }

                onNode(tag).fetchSemanticsNode().config[SemanticsProperties.EditableText].text shouldBe "ABC123"
            }
        }

        test("leaving the editor with changes asks first") {
            appTest {
                click(hasContentDescription(text(Res.string.inventory_add)))
                type(field(Res.string.inventory_tag_id), "A1")

                click(hasContentDescription(text(Res.string.core_back)))
                click(button(Res.string.inventory_discard_action))

                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_empty)), TIMEOUT)
            }
        }

        test("the list can be searched") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1").copy(brand = "Petzl"))
            server.put(gearItem("i2", tagId = "A2").copy(brand = "Edelrid"))
            appTest(server) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)

                type(hasSetTextAction() and hasText(text(Res.string.inventory_search)), "edel")

                waitUntilDoesNotExist(hasText("A1"), TIMEOUT)
                waitUntilAtLeastOneExists(hasText("A2"), TIMEOUT)
            }
        }

        test("several identical items can be added at once and appear as one group") {
            val server = FakeServer()
            appTest(server) {
                click(hasContentDescription(text(Res.string.inventory_add)))
                type(field(Res.string.inventory_tag_id), "Q09")
                onNode(field(Res.string.inventory_count)).performTextReplacement("3")
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_count_result, "Q09", "Q11")), TIMEOUT)
                choose(Res.string.inventory_category, text(Res.string.inventory_category_quickdraw))
                choose(Res.string.inventory_material, material().name)
                type(field(Res.string.inventory_model), "Spirit")
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(hasText("Q11"), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.pushed.flatten().size == 3 }

                click(button(Res.string.inventory_group_by_model))
                val group = hasText(text(Res.string.inventory_group_title, 3, "Spirit"))
                waitUntilAtLeastOneExists(group, TIMEOUT)
                onNode(hasText("Q10")).assertDoesNotExist()
                click(group)
                waitUntilAtLeastOneExists(hasText("Q10"), TIMEOUT)
            }
        }

        test("the list can be filtered by category, and the filter can be removed") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            server.put(gearItem("i2", tagId = "A2").copy(category = Category.ROPE, brand = "Edelrid"))
            appTest(server) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)

                choose(Res.string.inventory_category, text(Res.string.inventory_category_rope))
                waitUntilDoesNotExist(hasText("A1"), TIMEOUT)

                click(button(Res.string.inventory_category_rope))
                click(button(Res.string.core_all))
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
            }
        }

        test("details of the category can be entered, and problems are pointed out") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1").copy(category = Category.ROPE))
            server.put(gearItem("i2", tagId = "A2"))
            appTest(server) {
                click(hasText("A1"))
                click(hasContentDescription(text(Res.string.inventory_edit)))
                onNode(field(Res.string.inventory_tag_id)).performTextReplacement("A2")
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_tag_duplicate)), TIMEOUT)

                type(field(Res.string.inventory_attribute_rope_diameter), "wide")
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_errors)), TIMEOUT)

                onNode(field(Res.string.inventory_attribute_rope_diameter)).performTextReplacement("9,8")
                waitUntilDoesNotExist(hasText(text(Res.string.inventory_errors)), TIMEOUT)
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText("9.8"), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) {
                    server.item("i1")?.attributes == mapOf("rope.diameterMm" to "9.8")
                }
            }
        }

        test("an item can be retired with a reason") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            appTest(server) {
                click(hasText("A1"))
                click(hasContentDescription(text(Res.string.inventory_edit)))
                choose(Res.string.inventory_condition, text(Res.string.inventory_condition_retired))
                type(field(Res.string.inventory_retired_reason), "Fall")
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(hasText("Fall"), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.item("i1")?.retiredReason == "Fall" }
                server.item("i1")?.retiredAt.shouldNotBeNull()
            }
        }

        test("a kit is put together, filters the list and can be deleted without its items") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            server.put(gearItem("i2", tagId = "A2"))
            server.put(gearItem("i3", tagId = "B1"))
            appTest(server) {
                waitUntilAtLeastOneExists(hasText("B1"), TIMEOUT)
                click(tab(Res.string.inventory_kits_title))
                click(hasContentDescription(text(Res.string.inventory_kit_add)))
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_errors)), TIMEOUT)

                type(field(Res.string.inventory_kit_name), "Alpine rack")
                click(hasText("B1"))
                type(hasText(text(Res.string.inventory_search)), "a")
                waitUntilDoesNotExist(hasText("B1"), TIMEOUT)
                click(button(Res.string.inventory_kit_select_shown))
                click(hasText("A1"))
                click(button(Res.string.core_save))
                waitUntilDoesNotExist(field(Res.string.inventory_kit_name), TIMEOUT)

                click(hasText("Alpine rack"))
                waitUntilAtLeastOneExists(hasText("A2"), TIMEOUT)
                onNode(hasText("A1")).assertDoesNotExist()
                waitUntil(timeoutMillis = TIMEOUT) { server.kits().map { it.itemIds } == listOf(listOf("i3", "i2")) }

                click(hasContentDescription(text(Res.string.core_back)))
                click(tab(Res.string.inventory_items_title))
                choose(Res.string.inventory_kit, "Alpine rack")
                waitUntilDoesNotExist(hasText("A1"), TIMEOUT)

                click(tab(Res.string.inventory_kits_title))
                click(hasText("Alpine rack"))
                click(hasContentDescription(text(Res.string.inventory_kit_delete_title)))
                click(button(Res.string.core_delete))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_kits_empty)), TIMEOUT)

                click(tab(Res.string.inventory_items_title))
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.kits().isEmpty() }
            }
        }

        test("a kit can be changed, and the item shows it") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            server.put(gearItem("i2", tagId = "A2"))
            server.put(gearItem("i3", tagId = "A3", condition = Condition.RETIRED))
            server.put(kit("k1", "Rack", "i1"))
            appTest(server, openedRoute = KitRoute("k1")) {
                click(hasContentDescription(text(Res.string.inventory_edit)))
                waitUntilAtLeastOneExists(hasText("A2") and isToggleable(), TIMEOUT)
                onNode(hasText("A3")).assertDoesNotExist()
                click(hasText("A1") and isToggleable())
                click(hasText("A2") and isToggleable())
                click(button(Res.string.core_save))

                waitUntil(timeoutMillis = TIMEOUT) { server.kits().single().itemIds == listOf("i2") }
                click(hasText("A2") and hasClickAction())
                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
                onNode(hasText("Rack")).assertExists()
            }
        }

        test("the editor says if the kit does not exist") {
            appTest(FakeServer(), openedRoute = KitEditorRoute("gone")) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_kit_not_found)), TIMEOUT)
            }
        }

        test("the first page shows what needs attention, and only the chosen kind if wanted") {
            val server = FakeServer()
            (1..7).forEach { server.put(gearItem("i$it", tagId = "A$it", condition = Condition.DAMAGED)) }
            server.put(gearItem("i8", tagId = "B1"))
            appTest(server, openedRoute = null) {
                val showAll = hasText(text(Res.string.dashboard_show_all, 7))
                waitUntilAtLeastOneExists(showAll, TIMEOUT)
                onNode(hasText("A5")).assertExists()
                onNode(hasText("A6")).assertDoesNotExist()

                click(showAll)
                waitUntilAtLeastOneExists(hasText("A6"), TIMEOUT)
                onNode(hasText("B1")).assertDoesNotExist()

                // The number at the top takes the choice back.
                click(tab(Res.string.inventory_status_do_not_use))
                waitUntilAtLeastOneExists(showAll, TIMEOUT)
            }
        }

        test("the first page names the next check if everything is fine") {
            val server = FakeServer()
            val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
            server.put(gearItem("i1", tagId = "A1").copy(purchaseDate = today))
            server.put(gearItem("i2", tagId = "A2", condition = Condition.RETIRED))
            appTest(server, openedRoute = null) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.dashboard_all_fine), substring = true), TIMEOUT)
                onNode(hasText("A1", substring = true)).assertExists()
            }
        }

        test("the first page does not call retired gear fine") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1", condition = Condition.RETIRED))
            appTest(server, openedRoute = null) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.dashboard_none_in_use)), TIMEOUT)
            }
        }

        test("the first page does not reassure anybody if only a part of the gear could be loaded") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1", condition = Condition.RETIRED))
            server.put(gearItem("i2", tagId = "A2", condition = Condition.DAMAGED))
            server.pageSize = 1
            server.beforeAnswer = { if (server.pulledSince.size == 1) server.isOnline = false }
            appTest(server, openedRoute = null) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.dashboard_incomplete)), TIMEOUT)
                onNode(hasText(text(Res.string.dashboard_none_in_use))).assertDoesNotExist()
            }
        }

        test("copies of an item that was opened on the first page are shown") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1", condition = Condition.DAMAGED))
            appTest(server, openedRoute = null) {
                click(tab(Res.string.inventory_items_title))
                type(hasText(text(Res.string.inventory_search)), "a")
                click(tab(Res.string.dashboard_title))

                click(hasText("A1"))
                click(hasContentDescription(text(Res.string.inventory_copy)))
                type(field(Res.string.inventory_tag_id), "B1")
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
                onNode(hasText("B1")).assertExists()

                click(hasContentDescription(text(Res.string.inventory_copy)))
                type(field(Res.string.inventory_tag_id), "C1")
                onNode(field(Res.string.inventory_count)).performTextReplacement("2")
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText("C2"), TIMEOUT)
                onNode(tab(Res.string.inventory_items_title)).assertIsSelected()

                click(tab(Res.string.dashboard_title))
                waitUntilAtLeastOneExists(tab(Res.string.inventory_status_do_not_use), TIMEOUT)
                click(tab(Res.string.inventory_items_title))
                waitUntilAtLeastOneExists(hasText("C2"), TIMEOUT)
            }
        }

        test("the list keeps its search while other pages are open") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            server.put(gearItem("i2", tagId = "B1"))
            appTest(server) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                type(hasText(text(Res.string.inventory_search)), "b")
                click(tab(Res.string.dashboard_title))
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                click(tab(Res.string.inventory_items_title))
                waitUntilAtLeastOneExists(hasSetTextAction() and hasText("b"), TIMEOUT)
                onNode(hasText("A1")).assertDoesNotExist()
            }
        }

        test("a wide window shows the details next to the list") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1").copy(notes = "Has a scratch"))
            server.put(gearItem("i2", tagId = "B1").copy(notes = "Has a new sling"))
            appTest(server, windowWidth = WIDE_WINDOW) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_choose)), TIMEOUT)
                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText("Has a scratch"), TIMEOUT)
                click(hasText("B1"))
                waitUntilAtLeastOneExists(hasText("Has a new sling"), TIMEOUT)
                onNode(hasText("Has a scratch")).assertDoesNotExist()
                onNode(hasText("A1")).assertExists()

                // The editor has its own page and leads back to the same item.
                click(hasContentDescription(text(Res.string.inventory_edit)))
                type(field(Res.string.inventory_model), "Spirit")
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText("Has a new sling"), TIMEOUT)

                click(hasContentDescription(text(Res.string.inventory_delete_title)))
                click(button(Res.string.core_delete))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_choose)), TIMEOUT)
                onNode(hasText("B1")).assertDoesNotExist()
            }
        }

        test("details next to a list close if the item is deleted on another device") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1", condition = Condition.DAMAGED).copy(notes = "Has a scratch"))
            appTest(server, openedRoute = null, windowWidth = WIDE_WINDOW) {
                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText("Has a scratch"), TIMEOUT)

                server.delete(GearItem.ENTITY.name, "i1")
                onNode(hasScrollToIndexAction()).performTouchInput { swipeDown() }
                waitUntilDoesNotExist(hasText("Has a scratch"), TIMEOUT)
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_choose)), TIMEOUT)
            }
        }

        test("the main navigation is at the bottom of a phone and at the side of a wide window") {
            appTest(openedRoute = null) {
                waitUntilAtLeastOneExists(tab(Res.string.dashboard_title), TIMEOUT)
                (onNode(tab(Res.string.dashboard_title)).getBoundsInRoot().top > 700.dp) shouldBe true
            }
            appTest(openedRoute = null, windowWidth = WIDE_WINDOW) {
                waitUntilAtLeastOneExists(tab(Res.string.dashboard_title), TIMEOUT)
                (onNode(tab(Res.string.dashboard_title)).getBoundsInRoot().right < 100.dp) shouldBe true
            }
        }

        test("a wide window shows a kit next to the list of kits") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            server.put(kit("k1", "Rack", "i1"))
            appTest(server, openedRoute = KitsRoute, windowWidth = WIDE_WINDOW) {
                click(hasText("Rack"))
                click(hasText("A1"))
                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
                click(hasContentDescription(text(Res.string.core_back)))
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                onNode(tab(Res.string.inventory_kits_title)).assertIsSelected()
            }
        }

        test("a copy only needs a tag and is shown after it was saved") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1").copy(brand = "Petzl", model = "Spirit", notes = "Has a scratch"))
            appTest(server) {
                click(hasText("A1"))
                click(hasContentDescription(text(Res.string.inventory_copy)))
                type(field(Res.string.inventory_tag_id), "A2")
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
                onNode(hasText("A2")).assertExists()
                onNode(hasText("Has a scratch")).assertDoesNotExist()
                waitUntil(timeoutMillis = TIMEOUT) { server.pushed.isNotEmpty() }
                val copy =
                    server
                        .item(
                            server.pushed
                                .single()
                                .single()
                                .recordId,
                        ).shouldNotBeNull()
                copy.run { Triple(tagId, brand, model) } shouldBe Triple("A2", "Petzl", "Spirit")

                click(hasContentDescription(text(Res.string.core_back)))
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
            }
        }

        test("several copies are shown in the list") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            appTest(server) {
                click(hasText("A1"))
                click(hasContentDescription(text(Res.string.inventory_copy)))
                type(field(Res.string.inventory_tag_id), "A2")
                onNode(field(Res.string.inventory_count)).performTextReplacement("2")
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(hasText("A3"), TIMEOUT)
                onNode(hasText("A1")).assertExists()
            }
        }

        test("a copy opened by its address leads back to the list, and an archived material has to be replaced") {
            val archived = material(id = Ids.new(), name = "Hemp").copy(archived = true)
            val server = FakeServer()
            server.put(Material.ENTITY, Material.serializer(), archived)
            server.put(gearItem("i1", tagId = "A1").copy(materialId = archived.id))
            appTest(server, openedRoute = ItemEditorRoute(copyOf = "i1")) {
                type(field(Res.string.inventory_tag_id), "A2")
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_error_required)), TIMEOUT)

                choose(Res.string.inventory_material, material().name)
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)

                click(hasContentDescription(text(Res.string.core_back)))
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
            }
        }

        test("the browser app cannot change anything while the server is unreachable") {
            appTest(FakeServer().apply { isOnline = false }) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.sync_changes_paused)), TIMEOUT)
                waitUntilDoesNotExist(hasContentDescription(text(Res.string.inventory_add)), TIMEOUT)
            }
        }

        test("the export is a file with all gear, kits and checks, also those that were not sent yet") {
            val server = FakeServer()
            val item = gearItem("i1", tagId = "A1")
            server.put(item)
            server.put(kit("k1", "Rack", "i1"))
            val shared = mutableListOf<SharedFile>()
            appTest(server, onlineOnly = false, files = { shared += it }) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                server.isOnline = false
                click(hasText("A1"))
                click(button(Res.string.inspections_check_action))
                click(button(Res.string.inspections_check_action) and hasAnyAncestor(isDialog()))
                click(hasContentDescription(text(Res.string.core_back)))
                click(hasContentDescription(text(Res.string.account_title)))
                click(button(Res.string.export_action))

                waitUntil(timeoutMillis = TIMEOUT) { shared.isNotEmpty() }
                val export = GearJson.decodeFromString<GearExport>(shared.single().content)
                export.items.single().tagId shouldBe "A1"
                export.kits.single().itemIds shouldBe listOf("i1")
                export.inspections.single().inspectedAt shouldBe export.items.single().lastInspectionDate
                export.materials.single().id shouldBe item.materialId
                shared.single().name shouldEndWith ".json"
                server.pushed.size shouldBe 0
            }
        }

        test("nothing can be exported before all gear has arrived") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            server.pageSize = 1
            server.beforeAnswer = { if (server.pulledSince.size == 1) server.isOnline = false }
            appTest(server) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                click(hasContentDescription(text(Res.string.account_title)))
                waitUntilAtLeastOneExists(button(Res.string.export_action), TIMEOUT)
                onNode(button(Res.string.export_action)).assertIsNotEnabled()
            }
        }

        test("a failed export is reported and can be repeated") {
            var attempts = 0
            appTest(files = { if (++attempts == 1) error("No space left") }) {
                click(hasContentDescription(text(Res.string.account_title)))
                click(button(Res.string.export_action))
                waitUntilAtLeastOneExists(hasText(text(Res.string.export_failed)), TIMEOUT)

                click(button(Res.string.export_action))
                waitUntilDoesNotExist(hasText(text(Res.string.export_failed)), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { attempts == 2 }
            }
        }

        test("nobody sees the data of the previous user") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            appTest(server) { session ->
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                server.forget(GearItem.ENTITY, "i1")

                session.state.value = AuthState.SignedIn(UserInfo(id = "u2", username = "ben"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_empty)), TIMEOUT)

                onNode(hasText("A1")).assertDoesNotExist()
            }
        }

        test("two sessions at the same time do not share anything") {
            fun session() = UserSession(testUser, number = 1, platform(FakeServer(), FakeAuthSession(signedIn = true)))
            val (first, second) = session() to session()

            try {
                listOf(Inventory::class, InspectionDates::class, MaterialQueries::class).forEach { type ->
                    first.koin.koin.get<Any>(type) shouldNotBeSameInstanceAs second.koin.koin.get<Any>(type)
                }
            } finally {
                listOf(first, second).forEach { it.close() }
            }
        }

        test("the dates are written in the user's language") {
            formatDate(LocalDate(2026, 12, 29)).contains("2026") shouldBe true
        }
    })

private const val TIMEOUT = 5_000L
private const val PHONE_WIDTH = 420
private const val WIDE_WINDOW = 1280
private const val WINDOW_HEIGHT = 900

private fun text(
    resource: StringResource,
    vararg arguments: Any,
) = runBlocking { getString(resource, *arguments) }

private fun button(label: StringResource) = hasText(text(label)) and hasClickAction()

/** An entry of the main navigation. */
private fun tab(label: StringResource) = hasText(text(label)) and isSelectable()

private fun field(label: StringResource) = hasText(text(label)) and hasSetTextAction()

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.click(matcher: SemanticsMatcher) {
    val enabled = matcher and isEnabled()
    waitUntilAtLeastOneExists(enabled, TIMEOUT)
    // Not performClick, because that misses buttons that are scrolled out of sight.
    onAllNodes(enabled).onFirst().performSemanticsAction(SemanticsActions.OnClick)
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.type(
    matcher: SemanticsMatcher,
    text: String,
) {
    waitUntilAtLeastOneExists(matcher, TIMEOUT)
    onNode(matcher).performTextInput(text)
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.choose(
    field: StringResource,
    option: String,
) {
    click(hasText(text(field)) and hasClickAction())
    click(hasText(option) and hasClickAction())
}
