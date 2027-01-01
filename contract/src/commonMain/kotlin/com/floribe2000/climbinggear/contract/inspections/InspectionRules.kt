package com.floribe2000.climbinggear.contract.inspections

import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.Ids
import kotlinx.datetime.LocalDate

/** What an inspection means for the inspected item. */
object InspectionRules {
    const val MAX_ANSWERS = 200
    const val MAX_ANSWER_LENGTH = 500

    /** The outcome to suggest. The user can change it, for example to retire an item that passed. */
    fun outcomeFromAnswers(answers: List<InspectionAnswer>): InspectionOutcome =
        if (answers.any { it.failed }) InspectionOutcome.FAIL else InspectionOutcome.PASS

    /** Whether [answer] speaks against using the item any longer. The app stores it as [InspectionAnswer.failed]. */
    fun isFailing(
        question: ChecklistQuestion,
        answer: InspectionAnswer,
    ): Boolean =
        when (question.type) {
            QuestionType.YES_NO -> {
                answer.valueBool != null && answer.valueBool == question.failAnswer
            }

            QuestionType.CHOICE -> {
                question.choices.any {
                    it.fails &&
                        answer.valueChoice in setOf(it.text.en, it.text.de)
                }
            }

            QuestionType.NUMBER, QuestionType.TEXT, QuestionType.UNKNOWN -> {
                false
            }
        }

    /**
     * The condition to suggest after an inspection, or null if the user has to choose one, because the current one
     * comes from a newer app version. Passing does not undo wear, and no outcome brings a retired item back. A damaged
     * item that passes has been repaired.
     *
     * @param used whether the item has a first use date. An unused item stays new, however often it is checked.
     */
    fun conditionAfter(
        outcome: InspectionOutcome,
        previous: Condition,
        used: Boolean,
    ): Condition? =
        when {
            previous == Condition.RETIRED -> Condition.RETIRED
            outcome == InspectionOutcome.PASS -> conditionAfterPass(previous, used)
            outcome == InspectionOutcome.PASS_WITH_WEAR -> Condition.WORN
            outcome == InspectionOutcome.FAIL -> Condition.DAMAGED
            outcome == InspectionOutcome.RETIRE -> Condition.RETIRED
            else -> null
        }

    private fun conditionAfterPass(
        previous: Condition,
        used: Boolean,
    ): Condition? =
        when (previous) {
            Condition.NEW -> if (used) Condition.GOOD else Condition.NEW
            Condition.DAMAGED -> Condition.GOOD
            Condition.UNKNOWN -> null
            Condition.GOOD, Condition.WORN, Condition.RETIRED -> previous
        }

    /**
     * Returns [item] with condition, retirement and last inspection date updated after [inspection] was added.
     *
     * Only the newest inspection decides about the condition. So a check that was made offline and arrives late, or one
     * that is entered afterwards, does not replace what is known by now. The server does this when it accepts an
     * inspection. Clients do it as well, to show the result at once, but do not send the changed item.
     *
     * @param others the other inspections of the item
     */
    fun apply(
        item: GearItem,
        inspection: Inspection,
        others: Iterable<Inspection>,
    ): GearItem {
        val all = others.filter { it.id != inspection.id } + inspection
        require(all.all { it.itemId == item.id }) { "An inspection belongs to another item" }
        val dated = item.copy(lastInspectionDate = lastInspectionDate(all))
        val newest = all.filter { it.deletedAt == null }.maxWithOrNull(chronological)
        return when {
            newest?.id != inspection.id || inspection.resultingCondition == Condition.UNKNOWN -> {
                dated
            }

            inspection.resultingCondition == Condition.RETIRED -> {
                dated.copy(condition = Condition.RETIRED, retiredAt = item.retiredAt ?: inspection.inspectedAt)
            }

            else -> {
                dated.copy(condition = inspection.resultingCondition, retiredAt = null, retiredReason = null)
            }
        }
    }

    /** By date, then by when it was recorded. The id only makes the order the same on every device. */
    val chronological: Comparator<Inspection> = compareBy({ it.inspectedAt }, { it.createdAt }, { it.id })

    /** The value of `GearItem.lastInspectionDate`, given all inspections of the item. */
    fun lastInspectionDate(inspections: Iterable<Inspection>): LocalDate? =
        inspections.filter { it.deletedAt == null }.maxOfOrNull { it.inspectedAt }

    /** What the app checks before saving a new inspection and the server checks before accepting it. */
    fun problems(
        inspection: Inspection,
        today: LocalDate,
    ): Set<InspectionProblem> =
        buildSet {
            if (!Ids.isValid(inspection.id) || !Ids.isValid(inspection.itemId)) add(InspectionProblem.INVALID_ID)
            if (inspection.inspectedAt > GearItemRules.latestDate(today)) add(InspectionProblem.DATE_IN_FUTURE)
            if (inspection.outcome == InspectionOutcome.UNKNOWN) add(InspectionProblem.UNKNOWN_OUTCOME)
            if (inspection.resultingCondition == Condition.UNKNOWN) add(InspectionProblem.UNKNOWN_CONDITION)
            if (inspection.notes.orEmpty().length > GearItemRules.MAX_NOTES_LENGTH) add(InspectionProblem.TEXT_TOO_LONG)
            if (inspection.answers.size > MAX_ANSWERS || !inspection.answers.all(::isValid)) {
                add(InspectionProblem.INVALID_ANSWER)
            }
        }

    private fun isValid(answer: InspectionAnswer): Boolean {
        val values = listOfNotNull(answer.valueBool, answer.valueNumber, answer.valueText, answer.valueChoice)
        val texts =
            listOfNotNull(
                answer.questionTextSnapshot,
                answer.valueText,
                answer.valueChoice,
                answer.partNameSnapshot,
            )
        return Ids.isValid(answer.questionId) &&
            answer.partId?.let(Ids::isValid) != false &&
            values.size <= 1 &&
            // JSON cannot express NaN and infinity.
            answer.valueNumber?.isFinite() != false &&
            texts.all { it.length <= MAX_ANSWER_LENGTH }
    }
}

enum class InspectionProblem {
    INVALID_ID,

    /** Every later inspection would look older than this one and be ignored. */
    DATE_IN_FUTURE,
    UNKNOWN_OUTCOME,
    UNKNOWN_CONDITION,
    TEXT_TOO_LONG,

    /** Too many answers, or one with a malformed id, two values, or a text that is too long. */
    INVALID_ANSWER,
}
