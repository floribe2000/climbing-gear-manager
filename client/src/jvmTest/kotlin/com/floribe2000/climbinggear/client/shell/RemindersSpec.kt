package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.inspection
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.reminders.DailyReminder
import com.floribe2000.climbinggear.client.reminders.DueReminders
import com.floribe2000.climbinggear.client.reminders.Notice
import com.floribe2000.climbinggear.client.reminders.Reminder
import com.floribe2000.climbinggear.client.reminders.ReminderMemory
import com.floribe2000.climbinggear.client.reminders.ReminderNotifications
import com.floribe2000.climbinggear.client.reminders.ReminderPlatform
import com.floribe2000.climbinggear.client.reminders.ReminderSwitch
import com.floribe2000.climbinggear.client.reminders.ReminderSwitchState
import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_sync_title
import com.floribe2000.climbinggear.client.resources.account_title
import com.floribe2000.climbinggear.client.resources.core_back
import com.floribe2000.climbinggear.client.resources.dashboard_title
import com.floribe2000.climbinggear.client.resources.inspections_check_action
import com.floribe2000.climbinggear.client.resources.inventory_items_title
import com.floribe2000.climbinggear.client.resources.inventory_model
import com.floribe2000.climbinggear.client.resources.inventory_search
import com.floribe2000.climbinggear.client.resources.inventory_status_check_overdue
import com.floribe2000.climbinggear.client.resources.inventory_status_do_not_use
import com.floribe2000.climbinggear.client.resources.reminders_blocked
import com.floribe2000.climbinggear.client.resources.reminders_open_settings
import com.floribe2000.climbinggear.client.resources.reminders_switch
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.client.textile
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Instant

/** A phone that only remembers what it would do. */
private class FakeReminders {
    val shown = mutableListOf<Notice>()
    val kept = mutableListOf<Set<String?>>()
    var memory = emptySet<Reminder>()
    val updated = mutableListOf<Notice>()
    val switchState = MutableStateFlow(ReminderSwitchState())
    var settingsOpened = 0

    val platform =
        ReminderPlatform(
            switch =
                object : ReminderSwitch {
                    override val state = switchState

                    override fun change(isOn: Boolean) = switchState.update { it.copy(isOn = isOn) }

                    override fun openSystemSettings() {
                        settingsOpened++
                    }
                },
            memory =
                object : ReminderMemory {
                    override fun load() = memory

                    override fun save(reminders: Set<Reminder>) {
                        memory = reminders
                    }
                },
            notifications =
                object : ReminderNotifications {
                    override suspend fun show(
                        notice: Notice,
                        isNews: Boolean,
                    ) {
                        (if (isNews) shown else updated) += notice
                    }

                    override fun keepOnly(clubIds: Set<String?>) {
                        kept += clubIds
                    }
                },
        )

    /** What the user is told by one run of the daily job. */
    suspend fun run(container: AppContainer): List<Notice> {
        shown.clear()
        ofSignedInUser(container).remind()
        return shown.toList()
    }

    /** Waits for the login. */
    suspend fun ofSignedInUser(container: AppContainer): DueReminders =
        container.userSession
            .filterNotNull()
            .first()
            .koin.koin
            .get()
}

/** An item whose check is or was due in so many days. */
private fun itemDueIn(
    days: Int,
    tagId: String,
    owner: OwnerRef = OwnerRef.user(testUser.id),
    id: String = tagId,
): GearItem {
    val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
    val purchased = today.minus(material().checkIntervalDays - days, DateTimeUnit.DAY)
    return gearItem(id, tagId, owner = owner).copy(purchaseDate = purchased)
}

@OptIn(ExperimentalTestApi::class)
class RemindersSpec :
    FunSpec({
        /** Runs [test] with the app in the background, so without any window. */
        suspend fun inBackground(
            server: FakeServer,
            reminders: FakeReminders,
            test: suspend (AppContainer, FakeAuthSession) -> Unit,
        ) {
            server.put(
                Material.ENTITY,
                Material.serializer(),
                material(),
            )
            val scope = CoroutineScope(Job() + Dispatchers.Main)
            val session = FakeAuthSession(signedIn = true)
            val container =
                AppContainer(platform(server, session, onlineOnly = false, reminders = reminders.platform), scope)
            try {
                test(container, session)
            } finally {
                withContext(Dispatchers.Main) { container.userSession.value?.close() }
                scope.cancel()
            }
        }

        test("the user is told once about everything that is due") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(itemDueIn(-3, "A1"))
            server.put(itemDueIn(10, "A2"))
            server.put(itemDueIn(20, "A3"))
            server.put(itemDueIn(100, "A4"))
            inBackground(server, reminders) { container, _ ->
                val notice = reminders.run(container).single()
                notice.text shouldBe "1 check overdue, 2 checks due soon"
                notice.target shouldBe ReminderTarget.Dashboard()
                reminders.run(container).shouldBeEmpty()

                // A notification that is still visible changes without a sound.
                server.put(itemDueIn(100, "A3"))
                reminders.run(container).shouldBeEmpty()
                reminders.updated.last().text shouldBe "1 check overdue, 1 check due soon"

                // Something new brings the rest with it, because it replaces the notification.
                server.put(itemDueIn(-1, "A4"))
                reminders.run(container).single().text shouldBe "2 checks overdue, 1 check due soon"
            }
        }

        test("a reminder with one status opens exactly these items, and one about a single item the item") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(itemDueIn(-3, "A1").copy(brand = "Petzl", model = "Spirit"))
            inBackground(server, reminders) { container, _ ->
                val single = reminders.run(container).single()
                single.title shouldBe "A1 Petzl Spirit"
                single.target shouldBe ReminderTarget.Item("A1")

                server.put(itemDueIn(-3, "A2"))
                reminders.run(container).single().target shouldBe ReminderTarget.Dashboard(DerivedStatus.CHECK_OVERDUE)
            }
        }

        test("a reminder names the part that has to be replaced") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(Material.ENTITY, Material.serializer(), textile())
            val sling = gearPart("Sling", manufactureDate = LocalDate(2016, 6, 1))
            server.put(itemDueIn(-3, "A1").copy(parts = listOf(sling)))
            server.put(itemDueIn(-3, "A2"))
            inBackground(server, reminders) { container, _ ->
                reminders.run(container).single().text shouldBe "1 item too old, 1 check overdue"

                server.put(itemDueIn(100, "A2"))
                reminders.run(container)
                reminders.updated.last().text shouldStartWith "Sling: Too old since "
            }
        }

        test("a reminder does not claim a date that could be earlier") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(Material.ENTITY, Material.serializer(), textile())
            val parts = listOf(gearPart("Sling", LocalDate(2016, 6, 1)), gearPart("Loop", manufactureDate = null))
            server.put(itemDueIn(100, "A1").copy(parts = parts))
            inBackground(server, reminders) { container, _ ->
                val date = formatDate(LocalDate(2026, 5, 30))
                reminders.run(container).single().text shouldBe
                    "Sling: Too old since $date or earlier. Please replace it."
            }
        }

        test("what was checked on another device is not mentioned, and its notification disappears") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(itemDueIn(-3, "A1"))
            inBackground(server, reminders) { container, _ ->
                reminders.run(container).size shouldBe 1

                val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
                server.put(inspection("c1", "A1").copy(inspectedAt = today))
                reminders.run(container).shouldBeEmpty()
                reminders.kept.last().shouldBeEmpty()
            }
        }

        test("without a connection the stored gear is enough, but not before it was ever complete") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(itemDueIn(-3, "A1"))
            server.isOnline = false
            inBackground(server, reminders) { container, _ ->
                reminders.run(container).shouldBeEmpty()

                server.isOnline = true
                reminders.run(container).size shouldBe 1
                server.isOnline = false
                reminders.memory = emptySet()
                reminders.run(container).size shouldBe 1
            }
        }

        test("every club has its own notification") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.addClub("club", name = "Alpine club")
            server.join("club")
            server.put(itemDueIn(-3, "A1"))
            server.put(itemDueIn(5, "S1", OwnerRef.club("club")))
            server.put(itemDueIn(6, "S2", OwnerRef.club("club")))
            inBackground(server, reminders) { container, _ ->
                val notices = reminders.run(container).sortedBy { it.clubName.orEmpty() }
                notices.map { it.clubName } shouldContainExactly listOf(null, "Alpine club")
                notices.last().target shouldBe ReminderTarget.Dashboard(DerivedStatus.CHECK_DUE_SOON, "club")
                reminders.kept.last() shouldBe setOf(null, "club")
            }
        }

        test("signing out ends a reminder that is just being prepared") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(itemDueIn(-3, "A1"))
            inBackground(server, reminders) { container, session ->
                // Before the user signs out, because the first synchronisation can already lead to that.
                val dueReminders = reminders.ofSignedInUser(container)
                server.beforeAnswer = { session.logout() }
                dueReminders.remind()
                reminders.shown.shouldBeEmpty()
            }
        }

        test("a club whose gear has not arrived completely leads to no reminder") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(itemDueIn(-3, "A1"))
            inBackground(server, reminders) { container, _ ->
                reminders.run(container).size shouldBe 1

                server.addClub("club", name = "Alpine club")
                server.join("club")
                server.put(itemDueIn(-3, "S1", OwnerRef.club("club")))
                server.put(itemDueIn(-3, "S2", OwnerRef.club("club")))
                server.pageSize = 2
                server.beforeAnswer = { if (server.clubsPulledSince.size == 1) server.isOnline = false }
                reminders.run(container).shouldBeEmpty()
                reminders.kept.last() shouldBe setOf(null)

                server.beforeAnswer = {}
                server.isOnline = true
                reminders.run(container).single().clubName shouldBe "Alpine club"
            }
        }

        test("the next user neither sees reminders of the last one nor the page that one wanted to open") {
            val server = FakeServer()
            val reminders = FakeReminders()
            server.put(itemDueIn(-3, "A1"))
            inBackground(server, reminders) { container, session ->
                reminders.run(container)
                container.open(ReminderTarget.Dashboard().address)
                val before = container.userSession.value
                session.state.value = AuthState.SignedIn(UserInfo(Ids.new(), "ben"))
                container.userSession.first { it != null && it !== before }
                reminders.kept.last().shouldBeEmpty()
                reminders.memory.shouldBeEmpty()
                container.requestedPage.value shouldBe null
            }
        }

        test("the daily run plans the next one and only looks for gear if it makes sense") {
            val noon = Instant.parse("2026-06-15T12:00:00Z")

            suspend fun run(
                state: ReminderSwitchState,
                now: Instant = noon,
            ): List<String> {
                val reminders = FakeReminders()
                val steps = mutableListOf<String>()
                reminders.switchState.value = state
                DailyReminder(
                    reminders.platform.switch,
                    planNext = { steps += "plan" },
                    awaitUser = {
                        steps += "look"
                        throw CancellationException()
                    },
                    clock =
                        object : Clock {
                            override fun now() = now
                        },
                    zone = { TimeZone.UTC },
                ).let { daily -> runCatching { daily.run() } }
                return steps
            }
            run(ReminderSwitchState(isOn = false)).shouldBeEmpty()
            run(ReminderSwitchState(isOn = true)) shouldBe listOf("plan", "look")
            run(ReminderSwitchState(isOn = true, isBlocked = true)) shouldBe listOf("plan")
            // After a journey to the west.
            run(ReminderSwitchState(isOn = true), now = Instant.parse("2026-06-15T03:00:00Z")) shouldBe listOf("plan")
        }

        test("the switch is part of the account page and says if the system hides notifications") {
            val reminders = FakeReminders()
            appTest(reminders = reminders.platform) {
                click(hasContentDescription(text(Res.string.account_title)))
                click(hasText(text(Res.string.reminders_switch)))
                reminders.switchState.value.isOn shouldBe true
                onNode(hasText(text(Res.string.reminders_blocked))).assertDoesNotExist()

                reminders.switchState.update { it.copy(isBlocked = true) }
                click(button(Res.string.reminders_open_settings))
                reminders.settingsOpened shouldBe 1
            }
        }

        test("the web app offers no reminders") {
            appTest {
                click(hasContentDescription(text(Res.string.account_title)))
                waitUntilAtLeastOneExists(hasText(text(Res.string.account_sync_title)), TIMEOUT)
                onNode(hasText(text(Res.string.reminders_switch))).assertDoesNotExist()
            }
        }

        test("a reminder opens the first page with its status, also a second time") {
            val server = FakeServer()
            server.put(itemDueIn(-3, "A1"))
            server.put(gearItem("i2", tagId = "B1", condition = Condition.DAMAGED))
            val address = ReminderTarget.Dashboard(DerivedStatus.CHECK_OVERDUE).address
            lateinit var container: AppContainer
            appTest(server, onCreated = { container = it }) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                type(hasText(text(Res.string.inventory_search)), "b")
                container.open(address)
                val overdue = tab(Res.string.inventory_status_check_overdue)
                waitUntilAtLeastOneExists(overdue, TIMEOUT)
                onNode(overdue).assertIsSelected()
                onNode(hasText("B1")).assertDoesNotExist()

                // The user wants to see everything, and touches the next reminder later.
                click(overdue)
                waitUntilAtLeastOneExists(hasText("B1"), TIMEOUT)
                container.open(address)
                waitUntilDoesNotExist(hasText("B1"), TIMEOUT)

                // The other main pages stay as they were.
                click(tab(Res.string.inventory_items_title))
                waitUntilAtLeastOneExists(hasSetTextAction() and hasText("b"), TIMEOUT)
                click(tab(Res.string.dashboard_title))
                waitUntilAtLeastOneExists(tab(Res.string.inventory_status_do_not_use), TIMEOUT)
            }
        }

        test("a reminder about the gear of a club shows this club") {
            val clubId = Ids.new()
            val server = FakeServer()
            server.addClub(clubId, name = "Alpine club")
            server.join(clubId)
            server.put(itemDueIn(-3, "M1"))
            server.put(itemDueIn(-3, "S1", OwnerRef.club(clubId)))
            server.put(gearItem("S2", "S2", Condition.DAMAGED, OwnerRef.club(clubId)))
            lateinit var container: AppContainer
            appTest(server, openedRoute = null, onCreated = { container = it }) {
                waitUntilAtLeastOneExists(hasText("M1"), TIMEOUT)
                container.open(ReminderTarget.Dashboard(DerivedStatus.CHECK_OVERDUE, clubId).address)
                waitUntilAtLeastOneExists(hasText("S1"), TIMEOUT)
                onNode(hasText("M1")).assertDoesNotExist()
                onNode(hasText("S2")).assertDoesNotExist()
            }
        }

        test("a reminder does not close an editor, and waits for the login") {
            val id = Ids.new()
            val server = FakeServer()
            server.put(itemDueIn(-3, "A1", id = id))
            server.put(gearItem("i2", tagId = "B1"))
            lateinit var container: AppContainer
            lateinit var navigation: Navigator
            appTest(
                server,
                signedIn = false,
                openedRoute = ItemEditorRoute("i2"),
                onCreated = { container = it },
                onNavigation = { navigation = it },
            ) { session ->
                container.open(ReminderTarget.Item(id).address)
                session.login()
                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                click(hasContentDescription(text(Res.string.core_back)))

                type(field(Res.string.inventory_model), "Spirit")
                container.open(ReminderTarget.Dashboard(DerivedStatus.CHECK_OVERDUE).address)
                waitUntilAtLeastOneExists(tab(Res.string.inventory_status_check_overdue), TIMEOUT)
                runOnIdle { navigation.back() }
                waitUntilAtLeastOneExists(field(Res.string.inventory_model) and hasText("Spirit"), TIMEOUT)
            }
        }
    })
