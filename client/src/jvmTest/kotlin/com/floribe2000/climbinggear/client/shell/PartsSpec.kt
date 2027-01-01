package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_move_up
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.inspections_check_action
import com.floribe2000.climbinggear.client.resources.inventory_at_latest
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_category_sling
import com.floribe2000.climbinggear.client.resources.inventory_count
import com.floribe2000.climbinggear.client.resources.inventory_edit
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.client.resources.inventory_material
import com.floribe2000.climbinggear.client.resources.inventory_not_found
import com.floribe2000.climbinggear.client.resources.inventory_part_add
import com.floribe2000.climbinggear.client.resources.inventory_part_name
import com.floribe2000.climbinggear.client.resources.inventory_part_remove
import com.floribe2000.climbinggear.client.resources.inventory_part_replace
import com.floribe2000.climbinggear.client.resources.inventory_part_separate
import com.floribe2000.climbinggear.client.resources.inventory_part_separate_hint
import com.floribe2000.climbinggear.client.resources.inventory_part_tag
import com.floribe2000.climbinggear.client.resources.inventory_parts_title
import com.floribe2000.climbinggear.client.resources.inventory_replace_part
import com.floribe2000.climbinggear.client.resources.inventory_replace_part_row
import com.floribe2000.climbinggear.client.resources.inventory_split_action
import com.floribe2000.climbinggear.client.resources.inventory_split_confirm
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicate
import com.floribe2000.climbinggear.client.resources.inventory_tag_id
import com.floribe2000.climbinggear.client.textile
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration.Companion.milliseconds

/** Gear that is made of several parts. */
@OptIn(ExperimentalTestApi::class)
class PartsSpec :
    FunSpec({
        fun server() = FakeServer().apply { put(Material.ENTITY, Material.serializer(), textile()) }

        test("the list and the details name the part that has to be replaced first") {
            val server = server()
            val (sling, loop) = gearPart("Sling", LocalDate(2016, 6, 1)) to gearPart("Loop", LocalDate(2020, 6, 1))
            val item = gearItem("i1", tagId = "A1").copy(parts = listOf(loop, sling))
            server.put(
                item.copy(manufactureDate = LocalDate(2020, 1, 1), maxLifetimeFromManufactureDaysOverride = 3652),
            )
            val date = formatDate(LocalDate(2026, 5, 30))
            appTest(server) {
                val row = text(Res.string.inventory_replace_part_row, "Sling", date)
                waitUntilAtLeastOneExists(hasText(row, substring = true), TIMEOUT)

                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_parts_title)), TIMEOUT)
                onNodeWithText(text(Res.string.inventory_replace_part, "Sling")).assertExists()
                onNodeWithText("Loop").assertExists()
                onNodeWithText(formatDate(LocalDate(2030, 5, 30))).assertExists()
                // The item itself has a limit as well.
                onNodeWithText(formatDate(LocalDate(2029, 12, 31))).assertExists()
            }
        }

        test("a tag that a part of another item carries is pointed out") {
            val server = server()
            server.put(gearItem("i1", tagId = "A1").copy(parts = listOf(gearPart("Loop").copy(tagId = "K7"))))
            server.put(gearItem("i2", tagId = "K7"))
            appTest(server) {
                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_tag_duplicate)), TIMEOUT)
                onNodeWithText("Loop").assertExists()
            }
        }

        test("a date is not certain while the age of another part is unknown") {
            val server = server()
            val parts = listOf(gearPart("Sling", LocalDate(2016, 6, 1)), gearPart("Loop", manufactureDate = null))
            server.put(gearItem("i1", tagId = "A1").copy(parts = parts))
            appTest(server) {
                val date = text(Res.string.inventory_at_latest, formatDate(LocalDate(2026, 5, 30)))
                val row = text(Res.string.inventory_replace_part_row, "Sling", date)
                waitUntilAtLeastOneExists(hasText(row, substring = true), TIMEOUT)

                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText(date), TIMEOUT)
            }
        }

        test("a part can be added, and problems are pointed out") {
            val server = server()
            server.put(gearItem("i1", tagId = "A1").copy(manufactureDate = LocalDate(2020, 6, 1)))
            appTest(server, openedRoute = ItemEditorRoute("i1")) {
                click(button(Res.string.inventory_part_add))
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_errors)), TIMEOUT)

                type(field(Res.string.inventory_part_name), "Loop")
                type(field(Res.string.inventory_part_tag), "a1")
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_tag_duplicate)), TIMEOUT)
                chooseLast(Res.string.inventory_category, text(Res.string.inventory_category_sling))
                chooseLast(Res.string.inventory_material, textile().name)
                click(button(Res.string.core_save))

                waitUntil(timeoutMillis = TIMEOUT) { server.item("i1")?.parts?.size == 1 }
                server
                    .item("i1")
                    ?.parts
                    ?.single()
                    ?.run { Triple(name, materialId, manufactureDate) } shouldBe
                    Triple("Loop", textile().id, LocalDate(2020, 6, 1))
            }
        }

        test("an entry can be turned into a part, and the part can be replaced from the details") {
            val server = server()
            val entry = gearItem("i1", tagId = "A1").copy(materialId = textile().id)
            server.put(entry.copy(manufactureDate = LocalDate(2016, 6, 1)))
            appTest(server) {
                click(hasText("A1"))
                click(hasContentDescription(text(Res.string.inventory_edit)))
                click(button(Res.string.inventory_split_action))
                type(field(Res.string.inventory_part_name) and hasAnyAncestor(isDialog()), "Loop")
                chooseLast(Res.string.inventory_category, text(Res.string.inventory_category_sling))
                chooseLast(Res.string.inventory_material, material().name)
                click(button(Res.string.inventory_split_confirm))
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_replace_part, "Loop")), TIMEOUT)
                val old = server.pushedItem { it.parts.size == 1 }
                old.materialId shouldBe material().id
                old.manufactureDate shouldBe null
                old.parts.single().manufactureDate shouldBe LocalDate(2016, 6, 1)

                click(hasContentDescription(text(Res.string.inventory_part_replace), substring = true))
                type(field(Res.string.inventory_part_tag), "s1")
                click(button(Res.string.core_save) and hasAnyAncestor(isDialog()))

                val new = server.pushedItem { it.parts.single().manufactureDate == null }
                new.parts.single().firstUseDate shouldNotBe null
                new.parts.single().tagId shouldBe "S1"
            }
        }

        test("a replacement cannot be confirmed without a connection, so that it does not get lost") {
            val server = server()
            server.put(gearItem("i1", tagId = "A1").copy(parts = listOf(gearPart("Sling"), gearPart("Loop"))))
            lateinit var container: AppContainer
            appTest(server, onCreated = { container = it }) {
                click(hasText("A1"))
                click(hasContentDescription("${text(Res.string.inventory_part_replace)}: Loop"))
                val confirm = button(Res.string.core_save) and hasAnyAncestor(isDialog())
                waitUntilAtLeastOneExists(confirm and isEnabled(), TIMEOUT)
                server.isOnline = false
                container.userSession.value
                    .shouldNotBeNull()
                    .koin.koin
                    .get<SyncEngine>()
                    .requestSync()
                waitUntilAtLeastOneExists(confirm and isNotEnabled(), TIMEOUT)
            }
        }

        test("a part can become an item of its own") {
            val server = server()
            val carabiner = gearPart("Carabiner").copy(tagId = "K7", firstUseDate = LocalDate(2026, 1, 1))
            server.put(gearItem("i1", tagId = "G1").copy(parts = listOf(gearPart("Sling"), carabiner)))
            appTest(server) {
                click(hasText("G1"))
                click(hasContentDescription("${text(Res.string.inventory_part_separate)}: Carabiner"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_part_separate_hint)), TIMEOUT)
                waitUntilAtLeastOneExists(field(Res.string.inventory_tag_id) and hasText("K7"), TIMEOUT)
                // The tag belongs to the same piece.
                onNodeWithText(text(Res.string.inventory_tag_duplicate)).assertDoesNotExist()
                onNode(field(Res.string.inventory_count)).assertDoesNotExist()
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
                server
                    .pushedItem { it.parts.size == 1 }
                    .parts
                    .single()
                    .name shouldBe "Sling"
                server.items().single { it.id != "i1" }.run { Triple(tagId, name, firstUseDate) } shouldBe
                    Triple("K7", "Carabiner", LocalDate(2026, 1, 1))
            }
        }

        test("a part needs a tag to become an item, and has to be there still") {
            val server = server()
            val (sling, loop) = gearPart("Sling") to gearPart("Loop")
            val item = gearItem("i1", tagId = "G1").copy(parts = listOf(sling, loop))
            server.put(item)
            lateinit var container: AppContainer
            val route = ItemEditorRoute(copyOf = "i1", partId = loop.id)
            appTest(server, openedRoute = route, onCreated = { container = it }) {
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_error_required)), TIMEOUT)
                type(field(Res.string.inventory_tag_id), "K7")

                // Another device removes the part in the meantime.
                server.put(item.copy(parts = listOf(sling)))
                container.userSession.value
                    .shouldNotBeNull()
                    .koin.koin
                    .get<SyncEngine>()
                    .sync()
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_not_found)), TIMEOUT)
                server.items().map { it.id } shouldBe listOf("i1")
            }
        }

        test("a tag that occurs twice within an item is pointed out") {
            val server = server()
            server.put(gearItem("i1", tagId = "G1").copy(parts = listOf(gearPart("Loop").copy(tagId = "G1"))))
            appTest(server) {
                click(hasText("G1"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_tag_duplicate)), TIMEOUT)
            }
        }

        test("nothing can be replaced while a part has a category that only a newer app knows") {
            val server = server()
            val parts = listOf(gearPart("Sling"), gearPart("Loop").copy(category = Category.UNKNOWN))
            server.put(gearItem("i1", tagId = "A1").copy(parts = parts))
            appTest(server) {
                click(hasText("A1"))
                val replace = hasContentDescription("${text(Res.string.inventory_part_replace)}: Sling")
                waitUntilAtLeastOneExists(replace and isNotEnabled(), TIMEOUT)
            }
        }

        test("parts can be moved and removed, and keep an archived material") {
            val hemp = material(id = Ids.new(), name = "Hemp").copy(archived = true)
            val server = server()
            server.put(Material.ENTITY, Material.serializer(), hemp)
            val (sling, loop, cord) = listOf("Sling", "Loop", "Cord").map { gearPart(it).copy(materialId = hemp.id) }
            server.put(gearItem("i1", tagId = "A1").copy(parts = listOf(sling, loop, cord)))
            appTest(server, openedRoute = ItemEditorRoute("i1")) {
                click(hasContentDescription(text(Res.string.core_move_up, "Cord")))
                click(hasContentDescription(text(Res.string.inventory_part_remove, "Sling")))
                click(button(Res.string.core_save))

                server.pushedItem { it.parts.size == 2 }.parts shouldBe listOf(cord, loop)
            }
        }

        test("a copy needs another material if that of a part is archived") {
            val hemp = material(id = Ids.new(), name = "Hemp").copy(archived = true)
            val server = server()
            server.put(Material.ENTITY, Material.serializer(), hemp)
            server.put(gearItem("i1", tagId = "A1").copy(parts = listOf(gearPart("Loop").copy(materialId = hemp.id))))
            appTest(server, openedRoute = ItemEditorRoute(copyOf = "i1")) {
                type(field(Res.string.inventory_tag_id), "A2")
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_error_required)), TIMEOUT)

                chooseLast(Res.string.inventory_material, textile().name)
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
            }
        }
    })

/** Chooses in the field of the last part, or of the open dialog. The item has one with the same name. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.chooseLast(
    field: StringResource,
    option: String,
) {
    val fields = hasText(text(field)) and hasClickAction()
    waitUntilAtLeastOneExists(fields, TIMEOUT)
    onAllNodes(fields).onLast().performSemanticsAction(SemanticsActions.OnClick)
    click(hasText(option) and hasClickAction())
}

/** The item as the server knows it, once it meets the [condition]. */
private suspend fun FakeServer.pushedItem(condition: (GearItem) -> Boolean): GearItem =
    eventually(TIMEOUT.milliseconds) { item("i1").shouldNotBeNull().also { condition(it) shouldBe true } }
