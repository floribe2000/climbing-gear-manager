package com.floribe2000.climbinggear.client.reminders

import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.core.Ids
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ReminderTargetSpec :
    FunSpec({
        test("every page can be found again by its address") {
            val id = Ids.new()
            val addresses =
                mapOf(
                    ReminderTarget.Item(id) to "climbinggear://item/$id",
                    ReminderTarget.Dashboard() to "climbinggear://dashboard",
                    ReminderTarget.Dashboard(DerivedStatus.CHECK_OVERDUE) to
                        "climbinggear://dashboard?status=CHECK_OVERDUE",
                    ReminderTarget.Dashboard(clubId = id) to "climbinggear://dashboard?club=$id",
                    ReminderTarget.Dashboard(DerivedStatus.RETIRE_DUE, id) to
                        "climbinggear://dashboard?status=RETIRE_DUE&club=$id",
                )
            addresses.keys.associateWith { it.address } shouldBe addresses
            addresses.values.map(ReminderTarget::parse) shouldBe addresses.keys.toList()
        }

        test("other addresses lead nowhere, and unknown parameters are ignored") {
            listOf(
                "",
                "climbinggear://auth?code=1",
                "climbinggear://item/../account",
                "climbinggear://item/",
                "https://example.org/dashboard",
            ).map(ReminderTarget::parse) shouldBe List(5) { null }
            ReminderTarget.parse("climbinggear://dashboard?status=NEW_ONE&club=x&&a") shouldBe
                ReminderTarget.Dashboard()
        }
    })
