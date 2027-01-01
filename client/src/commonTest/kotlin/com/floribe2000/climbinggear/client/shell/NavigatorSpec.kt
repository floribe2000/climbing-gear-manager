package com.floribe2000.climbinggear.client.shell

import androidx.compose.runtime.mutableStateListOf
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.core.navigation.Page
import com.floribe2000.climbinggear.client.dashboard.api.DashboardRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemsRoute
import com.floribe2000.climbinggear.client.inventory.api.KitsRoute
import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class NavigatorSpec :
    FunSpec({
        val pages = mutableStateListOf<Page>()
        val left = mutableStateListOf<Page>()

        fun navigator(): Navigator {
            pages.clear()
            left.clear()
            pages += Page(DashboardRoute())
            return Navigator(pages, left)
        }

        test("the start page cannot be closed") {
            val navigator = navigator()
            navigator.back()
            navigator.close<DashboardRoute>() shouldBe false
            navigator.routes shouldContainExactly listOf(DashboardRoute())
        }

        test("closing a page twice does not close the one below") {
            val navigator = navigator()
            navigator.open(ItemsRoute)
            navigator.open(ItemRoute("1"))
            navigator.close<ItemRoute>() shouldBe true
            navigator.close<ItemRoute>() shouldBe false
            navigator.routes shouldContainExactly listOf(DashboardRoute(), ItemsRoute)
        }

        test("a main page comes back the way it was left, until the user goes back from it") {
            val navigator = navigator()
            navigator.showMainPage(ItemsRoute)
            val items = pages.last()
            navigator.showMainPage(KitsRoute)
            navigator.routes shouldContainExactly listOf(DashboardRoute(), KitsRoute)
            navigator.showMainPage(DashboardRoute())
            navigator.showMainPage(ItemsRoute)
            pages.last() shouldBe items

            navigator.back()
            navigator.showMainPage(ItemsRoute)
            pages.last() shouldNotBe items
        }

        test("only the newest state of a main page is kept") {
            val navigator = navigator()
            navigator.showMainPage(ItemsRoute)
            navigator.showMainPage(KitsRoute)
            navigator.open(ItemsRoute)
            val newest = pages.last()
            navigator.leaveMainPage()
            left.map { it.route } shouldContainExactly listOf(ItemsRoute)
            navigator.showMainPage(ItemsRoute)
            pages.last() shouldBe newest
            left.size shouldBe 0
        }

        test("a page that shows a list instead of itself is not kept") {
            val navigator = navigator()
            navigator.showMainPage(KitsRoute)
            navigator.open(ItemRoute("1"))
            navigator.showMainPage(ItemsRoute, asLeft = false)
            navigator.routes shouldContainExactly listOf(DashboardRoute(), ItemsRoute)
            left.size shouldBe 0
        }

        test("no page gets the state of one from before") {
            navigator()
            val before = pages.single()
            navigator()
            pages.single() shouldNotBe before
        }

        test("the same page twice has two states") {
            val navigator = navigator()
            navigator.open(ItemRoute("1"))
            navigator.open(ItemRoute("1"))
            pages.map { it.id }.distinct().size shouldBe 3
        }

        test("restoring keeps what is open already") {
            val navigator = navigator()
            navigator.open(ItemsRoute)
            navigator.open(ItemRoute("1"))
            val before = pages.toList()
            navigator.restore(listOf(DashboardRoute(), ItemsRoute, ItemEditorRoute("1")))
            pages.take(2) shouldContainExactly before.take(2)
            navigator.current shouldBe ItemEditorRoute("1")
        }

        test("a reminder replaces the overview, but opens above an editor") {
            val target = ReminderTarget.Dashboard(DerivedStatus.CHECK_OVERDUE)
            val overview = DashboardRoute("CHECK_OVERDUE")
            val navigator = navigator()
            navigator.showMainPage(ItemsRoute)
            navigator.open(target)
            navigator.routes shouldContainExactly listOf(overview)
            val first = pages.last()
            navigator.open(target)
            pages.single() shouldNotBe first

            navigator.open(ItemEditorRoute("1"))
            navigator.open(target)
            navigator.routes shouldContainExactly listOf(overview, ItemEditorRoute("1"), overview)
        }

        test("a reminder does not open an item twice") {
            val navigator = navigator()
            navigator.open(ReminderTarget.Item("1"))
            navigator.open(ReminderTarget.Item("1"))
            navigator.routes shouldContainExactly listOf(DashboardRoute(), ItemRoute("1"))
        }
    })
