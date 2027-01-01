package com.floribe2000.climbinggear.contract.gearconfig

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.core.Ids
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import kotlin.time.Instant

class QuestionRulesSpec :
    FunSpec({
        val question =
            ChecklistQuestion(
                id = Ids.new(),
                category = Category.ROPE,
                text = LocalizedText("Any cuts?", "Schnitte?"),
                type = QuestionType.YES_NO,
                failAnswer = true,
                updatedAt = Instant.parse("2026-12-31T10:00:00Z"),
            )
        val none = QuestionChoice(LocalizedText("none", "keine"))
        val deep = QuestionChoice(LocalizedText("deep", "tief"), fails = true)
        val choice = question.copy(type = QuestionType.CHOICE, choices = listOf(none, deep), failAnswer = null)

        test("complete questions have no problems") {
            listOf(
                question,
                question.copy(failAnswer = null, helpText = LocalizedText("Look closely", "Sieh genau hin")),
                choice,
                choice.copy(choices = listOf(deep, QuestionChoice(LocalizedText("OK", "OK")))),
                question.copy(type = QuestionType.NUMBER, failAnswer = null),
                question.copy(type = QuestionType.TEXT, failAnswer = null),
            ).flatMap(QuestionRules::problems) shouldContainExactly emptyList()
        }

        listOf(
            question.copy(id = "cuts") to QuestionProblem.INVALID_ID,
            question.copy(category = Category.UNKNOWN) to QuestionProblem.UNKNOWN_VALUE,
            question.copy(type = QuestionType.UNKNOWN, failAnswer = null) to QuestionProblem.UNKNOWN_VALUE,
            question.copy(text = LocalizedText("Any cuts?", " ")) to QuestionProblem.TEXT_MISSING,
            question.copy(helpText = LocalizedText("", "Sieh genau hin")) to QuestionProblem.TEXT_MISSING,
            choice.copy(choices = listOf(none, QuestionChoice(LocalizedText("deep", "")))) to
                QuestionProblem.TEXT_MISSING,
            question.copy(text = LocalizedText("x".repeat(301), "x")) to QuestionProblem.TEXT_TOO_LONG,
            question.copy(helpText = LocalizedText("x", "x".repeat(1_001))) to QuestionProblem.TEXT_TOO_LONG,
            choice.copy(choices = listOf(none, QuestionChoice(LocalizedText("x".repeat(101), "x")))) to
                QuestionProblem.TEXT_TOO_LONG,
            choice.copy(failAnswer = false) to QuestionProblem.INVALID_FAIL_ANSWER,
            choice.copy(choices = listOf(none)) to QuestionProblem.INVALID_CHOICES,
            choice.copy(choices = listOf(none, QuestionChoice(LocalizedText("light", "keine ")))) to
                QuestionProblem.INVALID_CHOICES,
            choice.copy(
                choices =
                    listOf(
                        QuestionChoice(LocalizedText("fast", "schnell")),
                        QuestionChoice(LocalizedText("almost", "fast")),
                    ),
            ) to QuestionProblem.INVALID_CHOICES,
            question.copy(choices = listOf(none, deep)) to QuestionProblem.INVALID_CHOICES,
        ).forEachIndexed { index, (invalid, problem) ->
            test("problem ${index + 1}: $problem") {
                QuestionRules.problems(invalid) shouldContainExactly setOf(problem)
            }
        }
    })
