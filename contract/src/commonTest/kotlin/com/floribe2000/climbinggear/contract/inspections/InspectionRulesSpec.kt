package com.floribe2000.climbinggear.contract.inspections

import com.floribe2000.climbinggear.contract.ITEM_ID
import com.floribe2000.climbinggear.contract.MATERIAL_ID
import com.floribe2000.climbinggear.contract.carabiner
import com.floribe2000.climbinggear.contract.date
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.timestamp
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

private data class YesNoCase(
    val failAnswer: Boolean?,
    val answer: Boolean?,
    val fails: Boolean,
)

private data class ConditionCase(
    val outcome: InspectionOutcome,
    val previous: Condition,
    val expected: Condition?,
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

        context("whether the answer to a yes/no question fails") {
            withData(
                YesNoCase(failAnswer = false, answer = false, fails = true),
                YesNoCase(failAnswer = false, answer = true, fails = false),
                YesNoCase(failAnswer = true, answer = true, fails = true),
                YesNoCase(failAnswer = true, answer = false, fails = false),
                YesNoCase(failAnswer = null, answer = true, fails = false),
                YesNoCase(failAnswer = null, answer = false, fails = false),
                YesNoCase(failAnswer = null, answer = null, fails = false),
            ) { (failAnswer, answer, fails) ->
                InspectionRules.isFailing(
                    question.copy(failAnswer = failAnswer),
                    InspectionAnswer("q1", "…", valueBool = answer),
                ) shouldBe fails
            }
        }

        context("whether a choice fails") {
            val choice =
                question.copy(
                    type = QuestionType.CHOICE,
                    choices =
                        listOf(
                            QuestionChoice(LocalizedText("none", "keine")),
                            QuestionChoice(LocalizedText("deep", "tief"), fails = true),
                        ),
                )

            withData(
                "none" to false,
                "keine" to false,
                "deep" to true,
                "tief" to true,
                null to false,
            ) { (answer, expected) ->
                InspectionRules.isFailing(choice, InspectionAnswer("q1", "…", valueChoice = answer)) shouldBe expected
            }
        }

        test("one failing answer is enough") {
            val passed = InspectionAnswer("q1", "…", valueBool = true)
            val failed = InspectionAnswer("q2", "…", valueBool = false, failed = true)

            InspectionRules.outcomeFromAnswers(listOf(passed, failed)) shouldBe InspectionOutcome.FAIL
            InspectionRules.outcomeFromAnswers(listOf(passed)) shouldBe InspectionOutcome.PASS
        }

        test("an inspection without questions passes") {
            InspectionRules.outcomeFromAnswers(emptyList()) shouldBe InspectionOutcome.PASS
        }

        context("condition after an inspection") {
            withData(
                ConditionCase(InspectionOutcome.PASS, Condition.NEW, Condition.NEW, used = false),
                ConditionCase(InspectionOutcome.PASS, Condition.NEW, Condition.GOOD),
                ConditionCase(InspectionOutcome.PASS, Condition.GOOD, Condition.GOOD),
                ConditionCase(InspectionOutcome.PASS, Condition.WORN, Condition.WORN),
                ConditionCase(InspectionOutcome.PASS, Condition.DAMAGED, Condition.GOOD),
                ConditionCase(InspectionOutcome.PASS, Condition.RETIRED, Condition.RETIRED),
                ConditionCase(InspectionOutcome.PASS, Condition.UNKNOWN, null),
                ConditionCase(InspectionOutcome.PASS_WITH_WEAR, Condition.GOOD, Condition.WORN),
                ConditionCase(InspectionOutcome.PASS_WITH_WEAR, Condition.RETIRED, Condition.RETIRED),
                ConditionCase(InspectionOutcome.FAIL, Condition.RETIRED, Condition.RETIRED),
                ConditionCase(InspectionOutcome.FAIL, Condition.GOOD, Condition.DAMAGED),
                ConditionCase(InspectionOutcome.RETIRE, Condition.GOOD, Condition.RETIRED),
            ) { (outcome, previous, expected, used) ->
                InspectionRules.conditionAfter(outcome, previous, used) shouldBe expected
            }
        }

        context("applying an inspection") {
            val checked = carabiner.copy(lastInspectionDate = date("2026-06-01"))

            fun later(
                condition: Condition,
                day: String,
                recordedAfter: Duration = 1.hours,
            ) = inspection.copy(
                id = Ids.new(),
                resultingCondition = condition,
                inspectedAt = date(day),
                createdAt = timestamp + recordedAfter,
            )

            test("sets the condition and the date") {
                val worn = inspection.copy(resultingCondition = Condition.WORN)

                InspectionRules.apply(carabiner, worn, emptyList()) shouldBe checked.copy(condition = Condition.WORN)
            }

            test("records when an item was retired, but only once") {
                val first = inspection.copy(resultingCondition = Condition.RETIRED)
                val second = later(Condition.RETIRED, "2026-07-01")

                val retired = InspectionRules.apply(carabiner, first, emptyList())

                retired.condition shouldBe Condition.RETIRED
                retired.retiredAt shouldBe date("2026-06-01")
                InspectionRules.apply(retired, second, listOf(first)).retiredAt shouldBe date("2026-06-01")
            }

            test("can bring a retired item back") {
                val retired =
                    carabiner.copy(
                        condition = Condition.RETIRED,
                        retiredAt = date("2026-01-01"),
                        retiredReason = "Lost",
                    )

                InspectionRules.apply(retired, inspection, emptyList()) shouldBe checked
            }

            test("a check that arrives late does not replace a newer result") {
                val damaged = later(Condition.DAMAGED, "2026-06-02")
                val item = InspectionRules.apply(carabiner, damaged, emptyList())

                InspectionRules.apply(item, inspection, listOf(damaged)) shouldBe item
            }

            test("on the same day the one recorded last decides, whatever arrives first") {
                val evening = later(Condition.DAMAGED, "2026-06-01", recordedAfter = 8.hours)
                val expected = checked.copy(condition = Condition.DAMAGED)

                val morningFirst = InspectionRules.apply(carabiner, inspection, emptyList())
                InspectionRules.apply(morningFirst, evening, listOf(inspection)) shouldBe expected

                val eveningFirst = InspectionRules.apply(carabiner, evening, emptyList())
                InspectionRules.apply(eveningFirst, inspection, listOf(evening)) shouldBe expected
            }

            test("a condition from a newer version is not written to the item") {
                val unknown = inspection.copy(resultingCondition = Condition.UNKNOWN)

                InspectionRules.apply(carabiner, unknown, emptyList()) shouldBe checked
            }

            test("is refused for another item") {
                shouldThrow<IllegalArgumentException> {
                    InspectionRules.apply(carabiner, inspection.copy(itemId = MATERIAL_ID), emptyList())
                }
            }
        }

        context("problems") {
            val today = date("2026-06-01")

            test("a normal inspection has none") {
                val answers =
                    listOf(
                        InspectionAnswer(Ids.new(), "Any cuts?"),
                        InspectionAnswer(Ids.new(), "Length?", valueNumber = 59.5, partId = Ids.new()),
                    )

                InspectionRules.problems(inspection, today) shouldBe emptySet()
                InspectionRules.problems(inspection.copy(answers = answers), today) shouldBe emptySet()
            }

            withData(
                nameFn = { (problem, _) -> problem.name },
                InspectionProblem.INVALID_ID to inspection.copy(itemId = "A12"),
                InspectionProblem.DATE_IN_FUTURE to inspection.copy(inspectedAt = date("2062-06-01")),
                InspectionProblem.UNKNOWN_OUTCOME to inspection.copy(outcome = InspectionOutcome.UNKNOWN),
                InspectionProblem.UNKNOWN_CONDITION to inspection.copy(resultingCondition = Condition.UNKNOWN),
                InspectionProblem.TEXT_TOO_LONG to inspection.copy(notes = "x".repeat(10_001)),
                InspectionProblem.INVALID_ANSWER to
                    inspection.copy(answers = List(201) { InspectionAnswer(Ids.new(), "…") }),
            ) { (problem, invalid) -> InspectionRules.problems(invalid, today) shouldBe setOf(problem) }

            withData(
                nameFn = { (name, _) -> name },
                "a malformed question id" to InspectionAnswer("q1", "…"),
                "a malformed part id" to InspectionAnswer(Ids.new(), "…", partId = "sling"),
                "no real number" to InspectionAnswer(Ids.new(), "…", valueNumber = Double.NaN),
                "two values" to InspectionAnswer(Ids.new(), "…", valueBool = true, valueText = "yes"),
                "a long question" to InspectionAnswer(Ids.new(), "x".repeat(501)),
                "a long text" to InspectionAnswer(Ids.new(), "…", valueText = "x".repeat(501)),
            ) { (_, answer) ->
                InspectionRules.problems(inspection.copy(answers = listOf(answer)), today) shouldBe
                    setOf(InspectionProblem.INVALID_ANSWER)
            }
        }

        test("the last inspection date ignores deleted inspections") {
            val older = inspection.copy(inspectedAt = date("2026-05-01"))
            val deleted = inspection.copy(inspectedAt = date("2026-07-01"), deletedAt = timestamp)

            InspectionRules.lastInspectionDate(listOf(older, inspection, deleted)) shouldBe date("2026-06-01")
            InspectionRules.lastInspectionDate(listOf(deleted)) shouldBe null
        }
    })
