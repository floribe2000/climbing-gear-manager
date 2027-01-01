package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.account.api.AccountRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialEditorRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialsRoute
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_logout
import com.floribe2000.climbinggear.client.resources.account_manage_materials
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.gearconfig_archived_title
import com.floribe2000.climbinggear.client.resources.gearconfig_check_interval
import com.floribe2000.climbinggear.client.resources.gearconfig_lifetime
import com.floribe2000.climbinggear.client.resources.gearconfig_material_add
import com.floribe2000.climbinggear.client.resources.gearconfig_material_name
import com.floribe2000.climbinggear.client.resources.gearconfig_move_down
import com.floribe2000.climbinggear.client.resources.gearconfig_save_failed
import com.floribe2000.climbinggear.client.resources.gearconfig_years
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.contract.gearconfig.Material
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private val admin = testUser.copy(roles = setOf(Roles.ADMIN))

/** The pages on which admins maintain what is the same for everybody. */
@OptIn(ExperimentalTestApi::class)
class GearConfigAdminSpec :
    FunSpec({
        test("an admin adds a material, changes it and archives it") {
            val server = FakeServer()
            appTest(server, openedRoute = AccountRoute, user = admin) {
                click(button(Res.string.account_manage_materials))
                click(hasContentDescription(text(Res.string.gearconfig_material_add)))
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_error_required)), TIMEOUT)
                type(field(Res.string.gearconfig_material_name), "Titanium")
                type(field(Res.string.gearconfig_lifetime), "3652")
                waitUntilAtLeastOneExists(hasText(text(Res.string.gearconfig_years, 10)), TIMEOUT)
                click(button(Res.string.core_save))

                // Not the text field of the editor, which is still visible while it closes.
                click(hasText("Titanium") and !hasSetTextAction())
                waitUntilAtLeastOneExists(field(Res.string.gearconfig_check_interval), TIMEOUT)
                onNode(field(Res.string.gearconfig_check_interval)).performTextReplacement("90")
                click(isToggleable())
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.gearconfig_archived_title)), TIMEOUT)

                server.materials().map { it.name } shouldContainExactly listOf(material().name, "Titanium")
                server.materials().last().run {
                    listOf(checkIntervalDays, maxLifetimeFromManufactureDays) shouldContainExactly listOf(90, 3652)
                    archived shouldBe true
                }
            }
        }

        test("the order of the materials can be changed") {
            val server = FakeServer()
            server.put(Material.ENTITY, Material.serializer(), material(id = "m2", name = "Steel").copy(sortOrder = 5))
            appTest(server, openedRoute = MaterialsRoute, user = admin) {
                click(hasContentDescription(text(Res.string.gearconfig_move_down)))

                waitUntil(timeoutMillis = TIMEOUT) { server.materials().first().name == "Steel" }
                server.materials().map { it.sortOrder } shouldContainExactly listOf(10, 20)
            }
        }

        test("without a connection the editor keeps what was entered") {
            val server = FakeServer()
            appTest(server, onlineOnly = false, openedRoute = MaterialEditorRoute(material().id), user = admin) {
                waitUntilAtLeastOneExists(field(Res.string.gearconfig_material_name), TIMEOUT)
                onNode(field(Res.string.gearconfig_material_name)).performTextReplacement("Alloy")
                server.isOnline = false
                click(button(Res.string.core_save))

                waitUntilAtLeastOneExists(hasText(text(Res.string.gearconfig_save_failed)), TIMEOUT)
                waitUntilAtLeastOneExists(hasText("Alloy") and hasSetTextAction(), TIMEOUT)
                server.isOnline = true
                click(button(Res.string.core_save))
                waitUntil(timeoutMillis = TIMEOUT) { server.materials().single().name == "Alloy" }
            }
        }

        test("only admins find the pages") {
            appTest(openedRoute = AccountRoute) {
                waitUntilAtLeastOneExists(button(Res.string.account_logout), TIMEOUT)

                waitUntilDoesNotExist(button(Res.string.account_manage_materials), TIMEOUT)
            }
        }
    })
