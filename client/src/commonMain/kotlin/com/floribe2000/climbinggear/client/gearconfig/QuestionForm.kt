package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionRules
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType

/** A text in both languages while it is entered. */
internal data class TextForm(
    val en: String = "",
    val de: String = "",
) {
    val isBlank: Boolean get() = en.isBlank() && de.isBlank()

    fun toText() = LocalizedText(en = en.trim(), de = de.trim())
}

internal data class ChoiceForm(
    val text: TextForm = TextForm(),
    val fails: Boolean = false,
    val remembered: Boolean = false,
)

/**
 * What the admin has entered for a question, valid or not.
 *
 * @property failAnswer only for yes/no questions, see [ChecklistQuestion.failAnswer]
 * @property choices only for choices. Kept while another type is selected, in case it was selected by mistake.
 */
internal data class QuestionForm(
    val text: TextForm = TextForm(),
    val help: TextForm = TextForm(),
    val type: QuestionType = QuestionType.YES_NO,
    val failAnswer: Boolean? = null,
    val choices: List<ChoiceForm> = List(QuestionRules.MIN_CHOICES) { ChoiceForm() },
    val archived: Boolean = false,
) {
    /** What prevents saving. The input fields already limit the length of the texts. */
    val errors: Set<QuestionFormError>
        get() =
            buildSet {
                if (text.en.isBlank()) add(QuestionFormError.TEXT_EN)
                if (text.de.isBlank()) add(QuestionFormError.TEXT_DE)
                if (!help.isBlank && help.en.isBlank()) add(QuestionFormError.HELP_EN)
                if (!help.isBlank && help.de.isBlank()) add(QuestionFormError.HELP_DE)
                if (type == QuestionType.CHOICE) addAll(choiceErrors())
            }

    private fun choiceErrors(): Set<QuestionFormError> {
        val texts = choices.map { it.text.toText() }
        val areComplete = texts.none { it.en.isEmpty() || it.de.isEmpty() }
        val areDifferent = QuestionRules.areDistinct(texts)
        return buildSet {
            if (!areComplete) add(QuestionFormError.CHOICE_EMPTY)
            // Empty ones are equal as well, but that is a problem of its own.
            if (areComplete && !areDifferent) add(QuestionFormError.CHOICES_EQUAL)
            if (choices.size < QuestionRules.MIN_CHOICES) add(QuestionFormError.CHOICES_TOO_FEW)
        }
    }

    /**
     * Puts the entered values into [question]. Only possible without [errors].
     *
     * What is the same as in [initial] keeps the value of [question], because another admin may have changed it while
     * the editor was open. Type, answers and what they mean belong together, so they are taken over together.
     */
    fun applyTo(
        question: ChecklistQuestion,
        initial: QuestionForm,
    ): ChecklistQuestion {
        val isAnswerEdited =
            type != initial.type || failAnswer != initial.failAnswer || choices != initial.choices
        val edited =
            question.copy(
                text = if (text == initial.text) question.text else text.toText(),
                helpText = if (help == initial.help) question.helpText else help.takeUnless { it.isBlank }?.toText(),
                archived = if (archived == initial.archived) question.archived else archived,
            )
        if (!isAnswerEdited) return edited
        return edited.copy(
            type = type,
            failAnswer = failAnswer.takeIf { type == QuestionType.YES_NO },
            choices =
                choices
                    .takeIf { type == QuestionType.CHOICE }
                    .orEmpty()
                    .map { QuestionChoice(it.text.toText(), it.fails, it.remembered) },
        )
    }
}

internal enum class QuestionFormError {
    TEXT_EN,
    TEXT_DE,
    HELP_EN,
    HELP_DE,
    CHOICE_EMPTY,
    CHOICES_EQUAL,
    CHOICES_TOO_FEW,
}

internal fun ChecklistQuestion.toForm() =
    QuestionForm(
        text = text.toForm(),
        help = helpText?.toForm() ?: TextForm(),
        type = type,
        failAnswer = failAnswer,
        choices =
            choices.map { ChoiceForm(it.text.toForm(), it.fails, it.remembered) }.ifEmpty { QuestionForm().choices },
        archived = archived,
    )

private fun LocalizedText.toForm() = TextForm(en, de)
