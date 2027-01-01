package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.gearconfig.api.localized
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * What the user has entered for one question. Only the property that belongs to the type of the question is set.
 *
 * @property choice the English text of the chosen answer
 * @property text a number or a text, valid or not
 */
@Serializable
internal data class AnswerForm(
    val yes: Boolean? = null,
    val choice: String? = null,
    val text: String = "",
)

/**
 * What the user has entered while checking an item.
 *
 * @property answers by [AskedQuestion.key]
 * @property chosenOutcome null as long as the user agrees with what follows from the answers, like [chosenCondition]
 * @property pickedDate null for today, also after midnight
 */
@Serializable
internal data class CheckForm(
    val answers: Map<String, AnswerForm> = emptyMap(),
    val chosenOutcome: InspectionOutcome? = null,
    val chosenCondition: Condition? = null,
    val pickedDate: LocalDate? = null,
    val notes: String = "",
)

/** @property isSerious gear could be used although it is not safe */
internal enum class Doubt(
    val isSerious: Boolean,
) {
    NO_QUESTIONS(isSerious = false),
    UNANSWERED(isSerious = false),
    PASSES_WITH_PROBLEM(isSerious = true),
    WAS_DAMAGED(isSerious = true),
}

/**
 * A [form] together with what it is about.
 *
 * @property questions those about the item, followed by those about its parts
 * @property remembered what is selected as long as the user has not answered the question, see [rememberedAnswers]
 */
internal data class Check(
    val item: GearItem,
    val questions: List<AskedQuestion>,
    val form: CheckForm,
    val remembered: Map<String, AnswerForm> = emptyMap(),
) {
    /** What is selected for every question that has an answer, by [AskedQuestion.key]. */
    val selected: Map<String, AnswerForm> = remembered + form.answers

    /** Includes questions that the user has forgotten, without a value, so that the history shows them. */
    val answers: List<InspectionAnswer> =
        questions.mapNotNull { asked ->
            val answer =
                (selected[asked.key] ?: AnswerForm())
                    .toAnswer(asked.question)
                    .copy(partId = asked.part?.id, partNameSnapshot = asked.part?.name)
            answer.takeIf { it.hasValue || asked.question.type.isExpected }
        }

    /** The [AskedQuestion.key] of every question whose answer makes the check fail. */
    val failing: Set<String> = answers.filter { it.failed }.mapTo(mutableSetOf()) { it.key }

    /** The [AskedQuestion.key] of every number that cannot be read. */
    val invalid: Set<String> =
        questions
            .filter { it.question.type == QuestionType.NUMBER }
            .map { it.key }
            .filterTo(mutableSetOf()) { key ->
                val text = form.answers[key]?.text.orEmpty()
                text.isNotBlank() && text.toNumber() == null
            }

    /** How many questions the user has forgotten. Numbers and texts are optional. */
    val unanswered: Int = answers.count { !it.hasValue }

    val outcome: InspectionOutcome = form.chosenOutcome ?: InspectionRules.outcomeFromAnswers(answers)

    /** Null if the user has to choose it. */
    val condition: Condition? =
        form.chosenCondition ?: InspectionRules.conditionAfter(outcome, item.condition, item.firstUseDate != null)

    /** What the user has to confirm before the check is saved. */
    val doubts: List<Doubt> =
        buildList {
            if (questions.isEmpty()) add(Doubt.NO_QUESTIONS)
            if (unanswered > 0) add(Doubt.UNANSWERED)
            if (outcome.passes && failing.isNotEmpty()) add(Doubt.PASSES_WITH_PROBLEM)
            if (outcome.passes && item.condition == Condition.DAMAGED) add(Doubt.WAS_DAMAGED)
        }

    /**
     * Changes the answer to the question with this [AskedQuestion.key].
     *
     * If another answer starts to fail, an outcome that lets the item pass is dropped. Otherwise the item could pass
     * although the user has found a serious problem after choosing it. The app never drops a worse outcome, because the
     * user can have a reason for it that no question covers.
     */
    fun answer(
        key: String,
        answer: AnswerForm,
    ): CheckForm = withAnswers(form.answers + (key to answer))

    /**
     * Takes over what was chosen in the check of an [other] item. Numbers and texts are left out, because they belong
     * to one item only, and so is what the questions do not allow any more. What is [remembered] about this item stays.
     */
    fun answerLike(
        other: GearItem,
        answers: List<InspectionAnswer>,
    ): CheckForm {
        val otherParts = item.partsLike(other) ?: return form
        return withAnswers(
            form.answers +
                questions.filter { it.key !in remembered }.mapNotNull { asked ->
                    answers
                        .to(
                            asked.question,
                            partId = asked.part?.let { otherParts[it.id] },
                        )?.toForm(asked.question)
                        ?.let {
                            asked.key to it
                        }
                },
        )
    }

    private fun withAnswers(answers: Map<String, AnswerForm>): CheckForm {
        val changed = copy(form = form.copy(answers = answers))
        val hasNewProblem = !failing.containsAll(changed.failing)
        return if (hasNewProblem && form.chosenOutcome?.passes != false) {
            changed.form.copy(chosenOutcome = null, chosenCondition = null)
        } else {
            changed.form
        }
    }

    /** Null as long as something is missing or [invalid]. */
    fun result(today: LocalDate): CheckResult? =
        condition?.takeIf { invalid.isEmpty() }?.let {
            CheckResult(form.pickedDate ?: today, outcome, it, form.notes, answers)
        }
}

/**
 * What the next check of an item starts with: the answers that are [QuestionChoice.remembered], if the question still
 * offers them. Only the last check that asked a question counts for it, so a wrong answer is corrected only once.
 * A part that was replaced has a new id, so nothing is remembered about it.
 *
 * @param earlier the inspections of the item, the newest one first
 */
internal fun rememberedAnswers(
    questions: List<AskedQuestion>,
    earlier: List<Inspection>,
): Map<String, AnswerForm> =
    questions
        .mapNotNull { asked ->
            val last = earlier.firstNotNullOfOrNull { it.answers.to(asked.question, asked.part?.id) }
            asked.question
                .choice(last?.valueChoice)
                ?.takeIf { it.remembered }
                ?.let { asked.key to AnswerForm(choice = it.text.en) }
        }.toMap()

private fun List<InspectionAnswer>.to(
    question: ChecklistQuestion,
    partId: String?,
): InspectionAnswer? = find { it.questionId == question.id && it.partId == partId }

/** Whether the item may be used after this. */
internal val InspectionOutcome.passes: Boolean
    get() = this == InspectionOutcome.PASS || this == InspectionOutcome.PASS_WITH_WEAR

/** What the item can be after the check. More than one only if it passes. */
internal val InspectionOutcome.possibleConditions: List<Condition>
    get() =
        when (this) {
            InspectionOutcome.PASS -> listOf(Condition.NEW, Condition.GOOD, Condition.WORN)
            InspectionOutcome.PASS_WITH_WEAR -> listOf(Condition.WORN)
            InspectionOutcome.FAIL -> listOf(Condition.DAMAGED)
            InspectionOutcome.RETIRE -> listOf(Condition.RETIRED)
            InspectionOutcome.UNKNOWN -> emptyList()
        }

/** Numbers and texts are often only useful for some items. A question from a newer app cannot be shown. */
private val QuestionType.isExpected get() = this == QuestionType.YES_NO || this == QuestionType.CHOICE

internal val InspectionAnswer.hasValue: Boolean
    get() = valueBool != null || valueChoice != null || valueNumber != null || valueText != null

private fun AnswerForm.toAnswer(question: ChecklistQuestion): InspectionAnswer {
    val empty = InspectionAnswer(question.id, question.text.localized)
    val answer =
        when (question.type) {
            QuestionType.YES_NO -> empty.copy(valueBool = yes)
            QuestionType.CHOICE -> empty.copy(valueChoice = question.choice(choice)?.text?.localized)
            QuestionType.NUMBER -> empty.copy(valueNumber = text.toNumber())
            QuestionType.TEXT -> empty.copy(valueText = text.trim().ifEmpty { null })
            QuestionType.UNKNOWN -> empty
        }
    return answer.copy(failed = InspectionRules.isFailing(question, answer))
}

/** Null if the question does not allow this answer any more. */
private fun InspectionAnswer.toForm(question: ChecklistQuestion): AnswerForm? =
    when (question.type) {
        QuestionType.YES_NO -> valueBool?.let { AnswerForm(yes = it) }
        QuestionType.CHOICE -> question.choice(valueChoice)?.let { AnswerForm(choice = it.text.en) }
        QuestionType.NUMBER, QuestionType.TEXT, QuestionType.UNKNOWN -> null
    }

/** @param text in any language */
private fun ChecklistQuestion.choice(text: String?): QuestionChoice? =
    choices.find { text != null && (it.text.en == text || it.text.de == text) }

/** With a comma or a point, because both are common. */
private fun String.toNumber(): Double? = trim().replace(',', '.').takeIf { numberFormat.matches(it) }?.toDoubleOrNull()

/** Kotlin also reads numbers like "1e5" and "NaN", and writes very large or small ones like that. */
private val numberFormat = Regex("""-?\d{1,6}(\.\d{1,3})?""")

/** 2 instead of 2.0. */
internal val Double.plainText: String get() = toString().removeSuffix(".0")
