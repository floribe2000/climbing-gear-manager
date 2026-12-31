package com.floribe2000.climbinggear.contract.gearconfig

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.core.Ids

/** What the editor checks before saving and the server checks before accepting. */
object QuestionRules {
    const val MAX_TEXT_LENGTH = 300
    const val MAX_HELP_LENGTH = 1_000
    const val MAX_CHOICE_LENGTH = 100
    const val MIN_CHOICES = 2
    const val MAX_CHOICES = 20

    fun problems(question: ChecklistQuestion): Set<QuestionProblem> =
        buildSet {
            if (!Ids.isValid(question.id)) add(QuestionProblem.INVALID_ID)
            if (question.category == Category.UNKNOWN || question.type == QuestionType.UNKNOWN) {
                add(QuestionProblem.UNKNOWN_VALUE)
            }
            val choices = question.choices.map { it.text }
            if ((choices + question.text + listOfNotNull(question.helpText)).any { !it.isComplete }) {
                add(QuestionProblem.TEXT_MISSING)
            }
            if (question.text.isLongerThan(MAX_TEXT_LENGTH) ||
                question.helpText?.isLongerThan(MAX_HELP_LENGTH) == true ||
                choices.any { it.isLongerThan(MAX_CHOICE_LENGTH) }
            ) {
                add(QuestionProblem.TEXT_TOO_LONG)
            }
            if (question.failAnswer != null && question.type != QuestionType.YES_NO) {
                add(QuestionProblem.INVALID_FAIL_ANSWER)
            }
            if (!areValid(choices, question.type)) add(QuestionProblem.INVALID_CHOICES)
        }

    /**
     * The answer is stored as the text that the user saw, without its language. So no choice may have the same text as
     * another one, not even in the other language.
     */
    fun areDistinct(choices: List<LocalizedText>): Boolean {
        val texts = choices.flatMap { listOf(it.en.trim(), it.de.trim()).distinct() }
        return texts.distinct().size == texts.size
    }

    private fun areValid(
        choices: List<LocalizedText>,
        type: QuestionType,
    ): Boolean =
        if (type == QuestionType.CHOICE) {
            choices.size in MIN_CHOICES..MAX_CHOICES && areDistinct(choices)
        } else {
            choices.isEmpty()
        }

    private val LocalizedText.isComplete get() = en.isNotBlank() && de.isNotBlank()

    private fun LocalizedText.isLongerThan(limit: Int) = en.length > limit || de.length > limit
}

enum class QuestionProblem {
    INVALID_ID,

    /** The category or the type comes from a newer app version. */
    UNKNOWN_VALUE,

    /** Every text is needed in every language. */
    TEXT_MISSING,
    TEXT_TOO_LONG,
    INVALID_FAIL_ANSWER,
    INVALID_CHOICES,
}
