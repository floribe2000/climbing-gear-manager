package com.floribe2000.climbinggear.client.shell

import com.floribe2000.climbinggear.client.account.api.AccountRoute
import com.floribe2000.climbinggear.client.clubs.api.ClubAdminRoute
import com.floribe2000.climbinggear.client.core.navigation.Addresses
import com.floribe2000.climbinggear.client.dashboard.api.DashboardRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialEditorRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialsRoute
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionCategoriesRoute
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionEditorRoute
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionsRoute
import com.floribe2000.climbinggear.client.inspections.api.CheckRoute
import com.floribe2000.climbinggear.client.inspections.api.InspectionRoute
import com.floribe2000.climbinggear.client.inspections.api.SessionRoute
import com.floribe2000.climbinggear.client.inspections.api.SessionsRoute
import com.floribe2000.climbinggear.client.inspections.api.StartSessionRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemsRoute
import com.floribe2000.climbinggear.client.inventory.api.KitEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.KitRoute
import com.floribe2000.climbinggear.client.inventory.api.KitsRoute
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class AddressesSpec :
    FunSpec({
        val addresses = Addresses(allRoutes)

        test("every page has an address that leads back to it") {
            mapOf(
                AccountRoute to "account",
                CheckRoute("1") to "check/1",
                CheckRoute("1", sessionId = "2") to "check/1?sessionId=2",
                ClubAdminRoute to "clubs",
                DashboardRoute() to "dashboard",
                DashboardRoute("CHECK_OVERDUE") to "dashboard?status=CHECK_OVERDUE",
                InspectionRoute("1") to "inspection/1",
                ItemEditorRoute() to "edit-item",
                ItemEditorRoute(copyOf = "1", clubId = "2") to "edit-item?copyOf=1&clubId=2",
                ItemRoute("a b/ä&?+") to "item/a%20b%2F%C3%A4%26%3F%2B",
                ItemsRoute to "items",
                KitEditorRoute("1") to "edit-kit?id=1",
                KitRoute("1") to "kit/1",
                KitsRoute to "kits",
                MaterialEditorRoute("1") to "edit-material?id=1",
                MaterialsRoute to "materials",
                QuestionCategoriesRoute to "questions",
                QuestionEditorRoute("SLING", "1") to "edit-question/SLING?id=1",
                QuestionsRoute("SLING") to "category-questions/SLING",
                SessionRoute("1") to "session/1",
                SessionsRoute to "checks",
                StartSessionRoute("1") to "start-session?clubId=1",
            ).forEach { (route, address) ->
                addresses.of(route) shouldBe address
                addresses.routeOf(address) shouldBe route
            }
        }

        test("bookmarks from before Navigation 3 still work") {
            addresses.routeOf("dashboard?status=null") shouldBe DashboardRoute()
            addresses.routeOf("edit-item?id=1&copyOf=null&clubId=null") shouldBe ItemEditorRoute("1")
        }

        test("an address that leads nowhere is not an error") {
            listOf(
                "",
                "nowhere",
                "item",
                "item/",
                "item/1/2",
                "item/%zz",
                "items/1",
                "?",
                "dashboard?x=1",
            ).forEach { address -> withClue(address) { addresses.routeOf(address).shouldBeNull() } }
        }
    })
