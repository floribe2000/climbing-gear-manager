package com.floribe2000.climbinggear.contract.inspections

import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import kotlinx.datetime.LocalDate

/** What an inspection means for the inspected item. */
object InspectionRules {
    /** The outcome to suggest. The user can change it, for example to retire an item that passed. */
    fun outcomeFromAnswers(
        questions: List<ChecklistQuestion>,
        answers: List<InspectionAnswer>,
    ): InspectionOutcome {
        val questionsById = questions.associateBy { it.id }
        val failed = answers.any { answer -> questionsById[answer.questionId]?.let { isFailing(it, answer) } ?: false }
        return if (failed) InspectionOutcome.FAIL else InspectionOutcome.PASS
    }

    fun isFailing(
        question: ChecklistQuestion,
        answer: InspectionAnswer,
    ): Boolean =
        when (question.type) {
            QuestionType.YES_NO -> answer.valueBool != null && answer.valueBool == question.failAnswer
            QuestionType.CHOICE -> answer.valueChoice != null && answer.valueChoice in question.failChoices.orEmpty()
            QuestionType.NUMBER, QuestionType.TEXT, QuestionType.UNKNOWN -> false
        }

    /**
     * The condition to suggest after an inspection. Passing does not undo wear, and it does not bring a retired item
     * back. A damaged item that passes has been repaired.
     *
     * @param used whether the item has been used. An unused item stays new, however often it is checked.
     */
    fun conditionAfter(
        outcome: InspectionOutcome,
        previous: Condition,
        used: Boolean,
    ): Condition =
        when (outcome) {
            InspectionOutcome.PASS -> {
                when (previous) {
                    Condition.NEW -> if (used) Condition.GOOD else Condition.NEW
                    Condition.DAMAGED -> Condition.GOOD
                    else -> previous
                }
            }

            InspectionOutcome.PASS_WITH_WEAR -> {
                Condition.WORN
            }

            InspectionOutcome.FAIL -> {
                Condition.DAMAGED
            }

            InspectionOutcome.RETIRE -> {
                Condition.RETIRED
            }

            InspectionOutcome.UNKNOWN -> {
                previous
            }
        }

    /**
     * Returns [item] with its condition and retirement updated.
     *
     * An inspection older than the newest known one changes nothing, so entering a forgotten check later does not
     * replace the current condition. `lastInspectionDate` is left alone: it follows from all inspections of the item,
     * see [lastInspectionDate].
     */
    fun apply(
        item: GearItem,
        inspection: Inspection,
    ): GearItem {
        require(inspection.itemId == item.id) { "The inspection belongs to another item" }
        val newest = item.lastInspectionDate
        if (newest != null && inspection.inspectedAt < newest) return item
        return if (inspection.resultingCondition == Condition.RETIRED) {
            item.copy(condition = Condition.RETIRED, retiredAt = item.retiredAt ?: inspection.inspectedAt)
        } else {
            item.copy(condition = inspection.resultingCondition, retiredAt = null, retiredReason = null)
        }
    }

    /** The value of `GearItem.lastInspectionDate`, given all inspections of the item. */
    fun lastInspectionDate(inspections: Iterable<Inspection>): LocalDate? =
        inspections.filter { it.deletedAt == null }.maxOfOrNull { it.inspectedAt }
}
