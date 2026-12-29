package com.floribe2000.climbinggear.contract.inspections

import com.floribe2000.climbinggear.contract.ITEM_ID
import com.floribe2000.climbinggear.contract.MATERIAL_ID
import com.floribe2000.climbinggear.contract.carabiner
import com.floribe2000.climbinggear.contract.date
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.timestamp
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

private data class YesNoCase(
    val failAnswer: Boolean?,
    val answer: Boolean?,
    val expected: InspectionOutcome,
)

private data class ConditionCase(
    val outcome: InspectionOutcome,
    val previous: Condition,
    val expected: Condition,
    val used: Boolean = true,
)

class InspectionRulesSpec :
    FunSpec({
        val question =
            ChecklistQuestion(
                id = "q1",
                category = Category.CARABINER,
                text = LocalizedText("Does the gate close?", "Schließt der Schnapper?"),
                type = QuestionType.YES_NO,
                updatedAt = timestamp,
            )
        val inspection =
            Inspection(
                id = "123e4567-e89b-42d3-a456-426614174002",
                owner = OwnerRef.user("u1"),
                itemId = ITEM_ID,
                inspectedAt = date("2026-06-01"),
                inspectorId = "u1",
                outcome = InspectionOutcome.PASS,
                resultingCondition = Condition.GOOD,
                createdAt = timestamp,
                updatedAt = timestamp,
            )

        fun outcome(
            question: ChecklistQuestion,
            answer: InspectionAnswer,
        ) = InspectionRules.outcomeFromAnswers(listOf(question), listOf(answer))

        context("outcome of a yes/no question") {
            withData(
                YesNoCase(failAnswer = false, answer = false, InspectionOutcome.FAIL),
                YesNoCase(failAnswer = false, answer = true, InspectionOutcome.PASS),
                YesNoCase(failAnswer = true, answer = true, InspectionOutcome.FAIL),
                YesNoCase(failAnswer = true, answer = false, InspectionOutcome.PASS),
                YesNoCase(failAnswer = null, answer = true, InspectionOutcome.PASS),
                YesNoCase(failAnswer = null, answer = false, InspectionOutcome.PASS),
                YesNoCase(failAnswer = null, answer = null, InspectionOutcome.PASS),
            ) { (failAnswer, answer, expected) ->
                outcome(
                    question.copy(failAnswer = failAnswer),
                    InspectionAnswer("q1", "…", valueBool = answer),
                ) shouldBe expected
            }
        }

        context("outcome of a choice") {
            val choice =
                question.copy(
                    type = QuestionType.CHOICE,
                    choices = listOf("none", "light", "deep"),
                    failChoices = listOf("deep"),
                )

            withData(
                "none" to InspectionOutcome.PASS,
                "light" to InspectionOutcome.PASS,
                "deep" to InspectionOutcome.FAIL,
            ) { (answer, expected) ->
                outcome(choice, InspectionAnswer("q1", "…", valueChoice = answer)) shouldBe expected
            }
        }

        test("one failing answer is enough") {
            val questions = listOf(question.copy(failAnswer = false), question.copy(id = "q2", failAnswer = false))
            val answers =
                listOf(InspectionAnswer("q1", "…", valueBool = true), InspectionAnswer("q2", "…", valueBool = false))

            InspectionRules.outcomeFromAnswers(questions, answers) shouldBe InspectionOutcome.FAIL
        }

        test("an inspection without questions passes") {
            InspectionRules.outcomeFromAnswers(emptyList(), emptyList()) shouldBe InspectionOutcome.PASS
        }

        context("condition after an inspection") {
            withData(
                ConditionCase(InspectionOutcome.PASS, Condition.NEW, Condition.NEW, used = false),
                ConditionCase(InspectionOutcome.PASS, Condition.NEW, Condition.GOOD),
                ConditionCase(InspectionOutcome.PASS, Condition.GOOD, Condition.GOOD),
                ConditionCase(InspectionOutcome.PASS, Condition.WORN, Condition.WORN),
                ConditionCase(InspectionOutcome.PASS, Condition.DAMAGED, Condition.GOOD),
                ConditionCase(InspectionOutcome.PASS, Condition.RETIRED, Condition.RETIRED),
                ConditionCase(InspectionOutcome.PASS_WITH_WEAR, Condition.GOOD, Condition.WORN),
                ConditionCase(InspectionOutcome.FAIL, Condition.GOOD, Condition.DAMAGED),
                ConditionCase(InspectionOutcome.RETIRE, Condition.GOOD, Condition.RETIRED),
            ) { (outcome, previous, expected, used) ->
                InspectionRules.conditionAfter(outcome, previous, used) shouldBe expected
            }
        }

        context("applying an inspection") {
            test("sets the condition") {
                val worn = inspection.copy(resultingCondition = Condition.WORN)

                InspectionRules.apply(carabiner, worn) shouldBe carabiner.copy(condition = Condition.WORN)
            }

            test("records when an item was retired, but only once") {
                val first = inspection.copy(resultingCondition = Condition.RETIRED)
                val second = first.copy(inspectedAt = date("2026-07-01"))

                val retired = InspectionRules.apply(carabiner, first)

                retired.condition shouldBe Condition.RETIRED
                retired.retiredAt shouldBe date("2026-06-01")
                InspectionRules.apply(retired, second).retiredAt shouldBe date("2026-06-01")
            }

            test("can bring a retired item back") {
                val retired =
                    carabiner.copy(
                        condition = Condition.RETIRED,
                        retiredAt = date("2026-01-01"),
                        retiredReason = "Lost",
                    )

                InspectionRules.apply(retired, inspection) shouldBe carabiner
            }

            test("does nothing if a newer inspection exists") {
                val item = carabiner.copy(lastInspectionDate = date("2026-06-02"))

                InspectionRules.apply(item, inspection.copy(resultingCondition = Condition.DAMAGED)) shouldBe item
            }

            test("replaces an inspection of the same day") {
                val item = carabiner.copy(lastInspectionDate = date("2026-06-01"))

                InspectionRules
                    .apply(item, inspection.copy(resultingCondition = Condition.DAMAGED))
                    .condition shouldBe Condition.DAMAGED
            }

            test("is refused for another item") {
                shouldThrow<IllegalArgumentException> {
                    InspectionRules.apply(carabiner, inspection.copy(itemId = MATERIAL_ID))
                }
            }
        }

        test("the last inspection date ignores deleted inspections") {
            val older = inspection.copy(inspectedAt = date("2026-05-01"))
            val deleted = inspection.copy(inspectedAt = date("2026-07-01"), deletedAt = timestamp)

            InspectionRules.lastInspectionDate(listOf(older, inspection, deleted)) shouldBe date("2026-06-01")
            InspectionRules.lastInspectionDate(listOf(deleted)) shouldBe null
        }
    })
