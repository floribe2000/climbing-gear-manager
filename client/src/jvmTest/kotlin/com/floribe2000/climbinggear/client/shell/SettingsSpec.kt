package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_due_soon
import com.floribe2000.climbinggear.client.resources.account_due_soon_days
import com.floribe2000.climbinggear.client.resources.account_title
import com.floribe2000.climbinggear.client.resources.core_back
import com.floribe2000.climbinggear.client.resources.inventory_status_check_due_soon
import com.floribe2000.climbinggear.client.userSettings
import io.kotest.core.spec.style.FunSpec
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

@OptIn(ExperimentalTestApi::class)
class SettingsSpec :
    FunSpec({
        test("the user chooses how early something is due soon, and all pages follow") {
            // The first check is 50 days from now.
            val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
            val purchased = today.minus(material().checkIntervalDays - 50, DateTimeUnit.DAY)
            val server = FakeServer()
            server.put(userSettings())
            server.put(gearItem("i1", tagId = "A1").copy(purchaseDate = purchased))
            appTest(server) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                onNode(hasText(text(Res.string.inventory_status_check_due_soon))).assertDoesNotExist()

                click(hasContentDescription(text(Res.string.account_title)))
                choose(Res.string.account_due_soon, text(Res.string.account_due_soon_days, 60))
                waitUntilAtLeastOneExists(hasText(text(Res.string.account_due_soon_days, 60)), TIMEOUT)
                click(hasContentDescription(text(Res.string.core_back)))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_status_check_due_soon)), TIMEOUT)
            }
        }

        test("without the settings of the server nothing can be chosen") {
            appTest {
                click(hasContentDescription(text(Res.string.account_title)))
                waitUntilAtLeastOneExists(hasText(text(Res.string.account_due_soon)), TIMEOUT)
                onNode(hasText(text(Res.string.account_due_soon))).assertIsNotEnabled()
            }
        }
    })
