package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.inventory.api.KitsRoute
import com.floribe2000.climbinggear.client.kit
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.clubs_own_gear
import com.floribe2000.climbinggear.client.resources.core_back
import com.floribe2000.climbinggear.client.resources.core_delete
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.dashboard_all_fine
import com.floribe2000.climbinggear.client.resources.dashboard_incomplete
import com.floribe2000.climbinggear.client.resources.dashboard_none_in_use
import com.floribe2000.climbinggear.client.resources.dashboard_show_all
import com.floribe2000.climbinggear.client.resources.dashboard_title
import com.floribe2000.climbinggear.client.resources.inspections_check_action
import com.floribe2000.climbinggear.client.resources.inventory_choose
import com.floribe2000.climbinggear.client.resources.inventory_copy
import com.floribe2000.climbinggear.client.resources.inventory_count
import com.floribe2000.climbinggear.client.resources.inventory_delete_title
import com.floribe2000.climbinggear.client.resources.inventory_edit
import com.floribe2000.climbinggear.client.resources.inventory_items_title
import com.floribe2000.climbinggear.client.resources.inventory_kits_title
import com.floribe2000.climbinggear.client.resources.inventory_model
import com.floribe2000.climbinggear.client.resources.inventory_search
import com.floribe2000.climbinggear.client.resources.inventory_status_do_not_use
import com.floribe2000.climbinggear.client.resources.inventory_tag_id
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** The overview, the lists and what is next to them. */
@OptIn(ExperimentalTestApi::class)
class MainPagesSpec :
    FunSpec({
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

        test("details next to a list are only shown for the inventory they belong to") {
            appTest(serverWithClub(), windowWidth = WIDE_WINDOW) {
                click(hasText("M1"))
                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)

                click(tab(Res.string.dashboard_title))
                click(button(Res.string.clubs_own_gear))
                click(hasText("Alpine club") and hasClickAction())
                click(tab(Res.string.inventory_items_title))
                waitUntilAtLeastOneExists(hasText("S1"), TIMEOUT)
                onNode(hasText("M1")).assertDoesNotExist()
                onNode(hasText(text(Res.string.inventory_choose))).assertExists()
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
    })
