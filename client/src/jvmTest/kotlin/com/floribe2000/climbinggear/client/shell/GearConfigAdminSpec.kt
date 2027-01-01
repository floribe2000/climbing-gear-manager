package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.account.api.AccountRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialEditorRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialsRoute
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionEditorRoute
import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.client.question
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_logout
import com.floribe2000.climbinggear.client.resources.account_manage_materials
import com.floribe2000.climbinggear.client.resources.account_manage_questions
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.core_yes
import com.floribe2000.climbinggear.client.resources.gearconfig_archived_title
import com.floribe2000.climbinggear.client.resources.gearconfig_check_interval
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_de
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_en
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_fails
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_remembered
import com.floribe2000.climbinggear.client.resources.gearconfig_fail_answer
import com.floribe2000.climbinggear.client.resources.gearconfig_fail_row
import com.floribe2000.climbinggear.client.resources.gearconfig_lifetime
import com.floribe2000.climbinggear.client.resources.gearconfig_material_add
import com.floribe2000.climbinggear.client.resources.gearconfig_material_name
import com.floribe2000.climbinggear.client.resources.gearconfig_move_down
import com.floribe2000.climbinggear.client.resources.gearconfig_question_add
import com.floribe2000.climbinggear.client.resources.gearconfig_question_text_de
import com.floribe2000.climbinggear.client.resources.gearconfig_question_text_en
import com.floribe2000.climbinggear.client.resources.gearconfig_question_type
import com.floribe2000.climbinggear.client.resources.gearconfig_save_failed
import com.floribe2000.climbinggear.client.resources.gearconfig_type_choice
import com.floribe2000.climbinggear.client.resources.gearconfig_years
import com.floribe2000.climbinggear.client.resources.inventory_category_carabiner
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.contract.gearconfig.GearConfigApi
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.io.IOException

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
                click(hasContentDescription(text(Res.string.gearconfig_move_down, material().name)))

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

        test("saving again after a lost answer does not add a second material") {
            val server = FakeServer()
            var isLost = false
            server.beforeAnswer = { path ->
                if (path == GearConfigApi.ADMIN_MATERIALS_PATH && !isLost) {
                    isLost = true
                    throw IOException("lost")
                }
            }
            appTest(server, openedRoute = MaterialEditorRoute(), user = admin) {
                type(field(Res.string.gearconfig_material_name), "Titanium")
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.gearconfig_save_failed)), TIMEOUT)

                click(button(Res.string.core_save))
                waitUntilDoesNotExist(field(Res.string.gearconfig_material_name), TIMEOUT)
            }
            server.materials().map { it.name } shouldContainExactly listOf(material().name, "Titanium")
        }

        test("an admin adds a question with several answers") {
            val server = FakeServer()
            server.put(question(text = "Does the gate close?").copy(sortOrder = 10))
            appTest(server, openedRoute = AccountRoute, user = admin) {
                click(button(Res.string.account_manage_questions))
                click(hasText(text(Res.string.inventory_category_carabiner)))
                waitUntilAtLeastOneExists(hasText("Does the gate close?"), TIMEOUT)
                click(hasContentDescription(text(Res.string.gearconfig_question_add)))
                type(field(Res.string.gearconfig_question_text_en), "How deep are the grooves?")
                type(field(Res.string.gearconfig_question_text_de), "Wie tief sind die Rillen?")
                choose(Res.string.gearconfig_question_type, text(Res.string.gearconfig_type_choice))
                listOf("none" to "keine", "deep" to "tief").forEachIndexed { index, (en, de) ->
                    type(field(Res.string.gearconfig_choice_en, index + 1), en)
                    type(field(Res.string.gearconfig_choice_de, index + 1), de)
                }
                onAllNodes(hasText(text(Res.string.gearconfig_choice_fails)) and isToggleable())[1]
                    .performSemanticsAction(SemanticsActions.OnClick)
                onAllNodes(hasText(text(Res.string.gearconfig_choice_remembered)) and isToggleable())[0]
                    .performSemanticsAction(SemanticsActions.OnClick)
                click(button(Res.string.core_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.gearconfig_fail_row, "deep")), TIMEOUT)

                val (old, new) = server.questions()
                old.text.en shouldBe "Does the gate close?"
                new.sortOrder shouldBe 20
                new.category shouldBe old.category
                new.choices shouldContainExactly
                    listOf(
                        QuestionChoice(LocalizedText("none", "keine"), remembered = true),
                        QuestionChoice(LocalizedText("deep", "tief"), fails = true),
                    )
            }
        }

        test("an admin decides which answer fails, and archives a question") {
            val server = FakeServer()
            server.put(question())
            appTest(server, openedRoute = QuestionEditorRoute("CARABINER", "q1"), user = admin) {
                choose(Res.string.gearconfig_fail_answer, text(Res.string.core_yes))
                click(isToggleable())
                click(button(Res.string.core_save))

                waitUntil(timeoutMillis = TIMEOUT) { server.questions().single().archived }
                server.questions().single() shouldBe
                    question().copy(
                        failAnswer = true,
                        archived = true,
                        updatedAt = server.questions().single().updatedAt,
                    )
            }
        }

        test("only admins find the pages") {
            appTest(openedRoute = AccountRoute) {
                waitUntilAtLeastOneExists(button(Res.string.account_logout), TIMEOUT)

                waitUntilDoesNotExist(button(Res.string.account_manage_materials), TIMEOUT)
                waitUntilDoesNotExist(button(Res.string.account_manage_questions), TIMEOUT)
            }
        }
    })
