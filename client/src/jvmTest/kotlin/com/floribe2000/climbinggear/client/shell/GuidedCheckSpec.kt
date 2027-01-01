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
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.inspection
import com.floribe2000.climbinggear.client.inspections.api.CheckRoute
import com.floribe2000.climbinggear.client.inspections.api.SessionRoute
import com.floribe2000.climbinggear.client.inspections.api.SessionsRoute
import com.floribe2000.climbinggear.client.inspections.api.StartSessionRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import com.floribe2000.climbinggear.client.question
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_back
import com.floribe2000.climbinggear.client.resources.core_cancel
import com.floribe2000.climbinggear.client.resources.core_delete
import com.floribe2000.climbinggear.client.resources.core_discard_title
import com.floribe2000.climbinggear.client.resources.core_no
import com.floribe2000.climbinggear.client.resources.core_yes
import com.floribe2000.climbinggear.client.resources.inspections_answer
import com.floribe2000.climbinggear.client.resources.inspections_answer_failed
import com.floribe2000.climbinggear.client.resources.inspections_answer_fails
import com.floribe2000.climbinggear.client.resources.inspections_answer_remembered
import com.floribe2000.climbinggear.client.resources.inspections_check_action
import com.floribe2000.climbinggear.client.resources.inspections_check_answer_like
import com.floribe2000.climbinggear.client.resources.inspections_check_damaged
import com.floribe2000.climbinggear.client.resources.inspections_check_impossible
import com.floribe2000.climbinggear.client.resources.inspections_check_no_questions
import com.floribe2000.climbinggear.client.resources.inspections_check_notes
import com.floribe2000.climbinggear.client.resources.inspections_check_save
import com.floribe2000.climbinggear.client.resources.inspections_check_title
import com.floribe2000.climbinggear.client.resources.inspections_check_with_questions
import com.floribe2000.climbinggear.client.resources.inspections_confirm_action
import com.floribe2000.climbinggear.client.resources.inspections_confirm_title
import com.floribe2000.climbinggear.client.resources.inspections_delete_title
import com.floribe2000.climbinggear.client.resources.inspections_history_empty
import com.floribe2000.climbinggear.client.resources.inspections_open_item
import com.floribe2000.climbinggear.client.resources.inspections_outcome
import com.floribe2000.climbinggear.client.resources.inspections_outcome_count
import com.floribe2000.climbinggear.client.resources.inspections_outcome_fail
import com.floribe2000.climbinggear.client.resources.inspections_outcome_pass_with_wear
import com.floribe2000.climbinggear.client.resources.inspections_outcome_retire
import com.floribe2000.climbinggear.client.resources.inspections_questions_not_loaded
import com.floribe2000.climbinggear.client.resources.inspections_session_continue
import com.floribe2000.climbinggear.client.resources.inspections_session_delete_title
import com.floribe2000.climbinggear.client.resources.inspections_session_finish
import com.floribe2000.climbinggear.client.resources.inspections_session_finish_explanation
import com.floribe2000.climbinggear.client.resources.inspections_session_items_missing
import com.floribe2000.climbinggear.client.resources.inspections_session_progress
import com.floribe2000.climbinggear.client.resources.inspections_session_reopen
import com.floribe2000.climbinggear.client.resources.inspections_session_start
import com.floribe2000.climbinggear.client.resources.inspections_session_start_action
import com.floribe2000.climbinggear.client.resources.inspections_sessions_title
import com.floribe2000.climbinggear.client.resources.inventory_condition_retired
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.client.resources.inventory_kit_select_shown
import com.floribe2000.climbinggear.client.session
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private fun server() =
    FakeServer().apply {
        put(gearItem("i1", tagId = "A1").copy(model = "Spirit"))
        put(gearItem("i2", tagId = "A2").copy(model = "Spirit"))
        put(question("q1", "Does the gate close?"))
        put(question("q2", "Is it for ropes?", Category.ROPE))
        put(question("q3", "Is it old?").copy(archived = true))
    }

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.waitForCheckOf(tagId: String) =
    waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_check_title, tagId)), TIMEOUT)

/** Checks with the questions of the category, for one item or for many. */
@OptIn(ExperimentalTestApi::class)
class GuidedCheckSpec :
    FunSpec({
        test("a session leads from item to item and shows what was found") {
            val server = server()
            server.put(gearItem("i3", tagId = "Z9", condition = Condition.RETIRED))
            appTest(server, openedRoute = null) {
                click(tab(Res.string.inspections_sessions_title))
                click(hasContentDescription(text(Res.string.inspections_session_start)))
                waitUntilAtLeastOneExists(hasText("A1") and isToggleable(), TIMEOUT)
                onNode(hasText("Z9")).assertDoesNotExist()
                click(button(Res.string.inspections_session_start_action))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_session_items_missing)), TIMEOUT)

                click(button(Res.string.inventory_kit_select_shown))
                click(button(Res.string.inspections_session_start_action))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_session_progress, 0, 2)), TIMEOUT)
                click(button(Res.string.inspections_session_continue))

                waitForCheckOf("A1")
                onNode(hasText("Is it for ropes?")).assertDoesNotExist()
                onNode(hasText("Is it old?")).assertDoesNotExist()
                click(button(Res.string.core_no))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_answer_fails)), TIMEOUT)
                click(button(Res.string.inspections_check_save))

                waitForCheckOf("A2")
                click(hasText(text(Res.string.inspections_check_answer_like, "A1")))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_answer_fails)), TIMEOUT)
                click(button(Res.string.core_yes))
                waitUntilDoesNotExist(hasText(text(Res.string.inspections_answer_fails)), TIMEOUT)
                click(button(Res.string.inspections_check_save))

                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_session_progress, 2, 2)), TIMEOUT)
                onNode(button(Res.string.inspections_session_continue)).assertDoesNotExist()
                click(button(Res.string.inspections_session_finish))
                waitUntilAtLeastOneExists(button(Res.string.inspections_session_reopen), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.sessions().singleOrNull()?.finishedAt != null }
            }
            val session = server.sessions().single()
            session.itemIds shouldContainExactly listOf("i1", "i2")
            val (first, second) = server.inspections().sortedBy { it.itemId }
            first.sessionId shouldBe session.id
            first.outcome shouldBe InspectionOutcome.FAIL
            first.answers shouldContainExactly
                listOf(InspectionAnswer("q1", "Does the gate close?", valueBool = false, failed = true))
            second.outcome shouldBe InspectionOutcome.PASS
            server.item("i1")?.condition shouldBe Condition.DAMAGED
            server.item("i2")?.condition shouldBe Condition.GOOD
        }

        test("a session is continued with what is left, and can be finished early") {
            val server = server()
            server.put(session("s1", "i1", "i2"))
            server.put(inspection("n1", "i1", sessionId = "s1"))
            appTest(server, openedRoute = SessionsRoute) {
                click(hasText("Annual check"))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_session_progress, 1, 2)), TIMEOUT)
                click(button(Res.string.inspections_session_continue))
                waitForCheckOf("A2")
                click(hasContentDescription(text(Res.string.core_back)))

                click(button(Res.string.inspections_session_finish))
                waitUntilAtLeastOneExists(
                    hasText(text(Res.string.inspections_session_finish_explanation, 1)),
                    TIMEOUT,
                )
                onNode(button(Res.string.inspections_session_finish) and hasAnyAncestor(isDialog()))
                    .performSemanticsAction(SemanticsActions.OnClick)
                waitUntil(timeoutMillis = TIMEOUT) { server.sessions().single().finishedAt != null }

                click(button(Res.string.inspections_session_reopen))
                waitUntilAtLeastOneExists(button(Res.string.inspections_session_continue), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.sessions().single().finishedAt == null }
            }
        }

        test("a deleted session leaves the inspections") {
            val server = server()
            server.put(session("s1", "i1"))
            server.put(inspection("n1", "i1", sessionId = "s1"))
            appTest(server, openedRoute = SessionRoute("s1")) {
                click(hasContentDescription(text(Res.string.inspections_session_delete_title)))
                click(button(Res.string.core_delete))
                waitUntil(timeoutMillis = TIMEOUT) { server.sessions().isEmpty() }
            }
            server.inspections().size shouldBe 1
        }

        test("the history shows the answers as they were given") {
            val server = server()
            server.put(session("s1", "i1", "i2"))
            server.put(
                inspection("n1", "i1", sessionId = "s1", outcome = InspectionOutcome.FAIL).copy(
                    answers =
                        listOf(
                            InspectionAnswer("q1", "Did the gate close?", valueBool = false, failed = true),
                            InspectionAnswer("q9", "How wide is it?", valueNumber = 2.5),
                        ),
                ),
            )
            appTest(server, openedRoute = SessionRoute("s1")) {
                val failed = text(Res.string.inspections_outcome_fail)
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_outcome_count, failed, 1)), TIMEOUT)
                click(hasText("A1"))
                waitUntilAtLeastOneExists(hasText("Did the gate close?"), TIMEOUT)
                onNode(hasText(text(Res.string.inspections_answer_failed, text(Res.string.core_no)))).assertExists()
                onNode(hasText("2.5")).assertExists()
                onNode(hasText("Annual check")).assertExists()

                click(button(Res.string.inspections_open_item))
                click(hasText(failed, substring = true) and hasClickAction())
                click(hasContentDescription(text(Res.string.inspections_delete_title)))
                click(button(Res.string.core_delete))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_history_empty)), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.inspections().isEmpty() }
            }
        }

        test("one item is checked on its own, and forgotten questions are pointed out") {
            val server = server()
            server.put(question("q4", "How long is it?").copy(type = QuestionType.NUMBER, failAnswer = null))
            appTest(server, openedRoute = ItemRoute("i1")) {
                click(button(Res.string.inspections_check_with_questions))
                waitForCheckOf("A1")
                click(button(Res.string.inspections_check_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_confirm_title)), TIMEOUT)
                click(button(Res.string.core_cancel))
                server.inspections().shouldBeEmpty()

                click(button(Res.string.core_yes))
                type(field(Res.string.inspections_answer), "x")
                click(button(Res.string.inspections_check_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_errors)), TIMEOUT)
                onNode(field(Res.string.inspections_answer)).performTextReplacement("12,5")
                choose(Res.string.inspections_outcome, text(Res.string.inspections_outcome_pass_with_wear))
                type(field(Res.string.inspections_check_notes), "Scratched")
                click(button(Res.string.inspections_check_save))

                waitUntilAtLeastOneExists(button(Res.string.inspections_check_action), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.inspections().isNotEmpty() }
            }
            val inspection = server.inspections().single()
            inspection.sessionId.shouldBeNull()
            inspection.resultingCondition shouldBe Condition.WORN
            inspection.notes shouldBe "Scratched"
            inspection.answers.map { it.valueNumber } shouldContainExactly listOf(null, 12.5)
        }

        test("what an item does not have is selected again in its next check") {
            val noLoop = QuestionChoice(LocalizedText("It has no loop", "Es hat keinen Bügel"), remembered = true)
            val intact = QuestionChoice(LocalizedText("Intact", "Intakt"))
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            server.put(
                question("q1", "Is the loop intact?")
                    .copy(type = QuestionType.CHOICE, failAnswer = null, choices = listOf(intact, noLoop)),
            )
            appTest(server, openedRoute = ItemRoute("i1")) {
                val note = hasText(text(Res.string.inspections_answer_remembered))
                click(button(Res.string.inspections_check_with_questions))
                click(hasText("It has no loop"))
                onNode(note).assertDoesNotExist()
                click(button(Res.string.inspections_check_save))

                click(button(Res.string.inspections_check_with_questions))
                waitUntilAtLeastOneExists(note, TIMEOUT)
                // Nothing was entered, so nothing is lost.
                click(hasContentDescription(text(Res.string.core_back)))
                click(button(Res.string.inspections_check_with_questions))
                waitUntilAtLeastOneExists(note, TIMEOUT)
                click(hasText("It has no loop"))
                waitUntilDoesNotExist(note, TIMEOUT)
                click(button(Res.string.inspections_check_save))

                click(button(Res.string.inspections_check_with_questions))
                click(hasText("Intact"))
                waitUntilDoesNotExist(note, TIMEOUT)
                click(button(Res.string.inspections_check_save))
                waitUntil(timeoutMillis = TIMEOUT) { server.inspections().size == 3 }
            }
            server
                .inspections()
                .sortedBy { it.createdAt }
                .map { it.answers.single().valueChoice } shouldContainExactly
                listOf("It has no loop", "It has no loop", "Intact")
        }

        test("a check also asks about the parts, and the history names them") {
            val server = server()
            server.put(question("q4", "Is it free of cuts?", Category.SLING))
            server.put(gearItem("i1", tagId = "A1").copy(parts = listOf(gearPart("Sling"))))
            appTest(server, openedRoute = ItemRoute("i1")) {
                click(button(Res.string.inspections_check_with_questions))
                waitUntilAtLeastOneExists(hasText("Is it free of cuts?"), TIMEOUT)
                onNode(hasText("Sling")).assertExists()
                click(button(Res.string.core_yes))
                onAllNodes(button(Res.string.core_no)).onLast().performSemanticsAction(SemanticsActions.OnClick)
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_answer_fails)), TIMEOUT)
                click(button(Res.string.inspections_check_save))

                val failed = text(Res.string.inspections_outcome_fail)
                click(hasText(failed, substring = true) and hasClickAction())
                waitUntilAtLeastOneExists(hasText("Sling: Is it free of cuts?"), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.item("i1")?.condition == Condition.DAMAGED }
            }
        }

        test("a part without questions is mentioned") {
            val server = server()
            server.put(gearItem("i1", tagId = "A1").copy(parts = listOf(gearPart("Sling"))))
            appTest(server, openedRoute = CheckRoute("i1")) {
                waitUntilAtLeastOneExists(hasText("Sling"), TIMEOUT)
                onNode(hasText(text(Res.string.inspections_check_no_questions))).assertExists()
            }
        }

        test("what was answered is not lost without asking") {
            appTest(server(), openedRoute = CheckRoute("i1")) {
                click(button(Res.string.core_yes))
                click(hasContentDescription(text(Res.string.core_back)))
                waitUntilAtLeastOneExists(hasText(text(Res.string.core_discard_title)), TIMEOUT)
            }
        }

        test("damaged gear does not pass without a warning") {
            val server = server()
            server.put(gearItem("i1", tagId = "A1", condition = Condition.DAMAGED))
            appTest(server, openedRoute = CheckRoute("i1")) {
                click(button(Res.string.core_yes))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_check_damaged)), TIMEOUT)
                click(button(Res.string.inspections_check_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_confirm_title)), TIMEOUT)
                server.inspections().shouldBeEmpty()
                click(button(Res.string.inspections_confirm_action))
                waitUntil(timeoutMillis = TIMEOUT) { server.item("i1")?.condition == Condition.GOOD }
            }
        }

        test("without a connection the item shows the result at once") {
            val server = server()
            appTest(server, onlineOnly = false, openedRoute = ItemRoute("i1")) {
                waitUntilAtLeastOneExists(hasText("A1"), TIMEOUT)
                click(button(Res.string.inspections_check_with_questions))
                click(button(Res.string.core_yes))
                server.isOnline = false
                choose(Res.string.inspections_outcome, text(Res.string.inspections_outcome_retire))
                click(button(Res.string.inspections_check_save))
                waitUntilAtLeastOneExists(hasText(text(Res.string.inventory_condition_retired)), TIMEOUT)
                server.inspections().shouldBeEmpty()

                server.isOnline = true
            }
        }

        test("nothing passes before the questions have been loaded") {
            val server = FakeServer()
            server.put(gearItem("i1", tagId = "A1"))
            appTest(server, openedRoute = CheckRoute("i1")) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_questions_not_loaded)), TIMEOUT)
                onNode(button(Res.string.inspections_check_save) and isEnabled()).assertDoesNotExist()
            }
        }

        test("a retired item cannot be checked") {
            val server = server()
            server.put(gearItem("i1", tagId = "A1", condition = Condition.RETIRED))
            appTest(server, openedRoute = CheckRoute("i1")) {
                waitUntilAtLeastOneExists(hasText(text(Res.string.inspections_check_impossible)), TIMEOUT)
                onNode(button(Res.string.inspections_check_save) and isEnabled())
                    .assertDoesNotExist()
            }
        }

        test("a session for a club only offers its gear and belongs to the club") {
            val server = serverWithClub()
            appTest(server, openedRoute = StartSessionRoute(clubId = "club")) {
                click(hasText("S1") and hasClickAction())
                onNode(hasText("M1")).assertDoesNotExist()
                click(button(Res.string.inspections_session_start_action))
                waitUntilAtLeastOneExists(button(Res.string.inspections_session_continue), TIMEOUT)
                waitUntil(timeoutMillis = TIMEOUT) { server.sessions().isNotEmpty() }
            }
            server.sessions().single().owner shouldBe OwnerRef.club("club")
        }
    })
