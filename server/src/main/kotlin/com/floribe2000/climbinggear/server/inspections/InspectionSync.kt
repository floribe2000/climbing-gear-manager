package com.floribe2000.climbinggear.server.inspections

import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncHandler
import com.floribe2000.climbinggear.server.core.sync.SyncWrite
import com.floribe2000.climbinggear.server.core.sync.isStorable
import com.floribe2000.climbinggear.server.inventory.api.GearItems

/**
 * Inspections, including "marked as checked". Each one also sets the date of the last inspection of its item. The new
 * condition is not taken over here: the client sends it as a change of the item, because the user has the last word.
 */
class InspectionSync(
    private val items: GearItems,
) : OwnedSyncHandler<Inspection>(Inspection.ENTITY, Inspection.serializer(), InspectionsTable) {
    override fun isValid(
        write: SyncWrite,
        record: Inspection,
        previous: Inspection?,
    ): Boolean =
        Ids.isValid(record.itemId) &&
            record.sessionId?.let(Ids::isValid) != false &&
            // Nobody can record an inspection in the name of somebody else.
            record.inspectorId == (previous?.inspectorId ?: write.principal.userId) &&
            record.inspectedAt.isStorable &&
            record.outcome != InspectionOutcome.UNKNOWN &&
            record.resultingCondition != Condition.UNKNOWN &&
            record.notes.orEmpty().length <= GearItemRules.MAX_NOTES_LENGTH &&
            hasValidAnswers(record.answers) &&
            items.ownerOf(record.itemId) == record.owner

    private fun hasValidAnswers(answers: List<InspectionAnswer>) =
        answers.size <= MAX_ANSWERS &&
            answers.all { answer ->
                Ids.isValid(answer.questionId) &&
                    listOfNotNull(answer.questionTextSnapshot, answer.valueText, answer.valueChoice)
                        .all { it.length <= GearItemRules.MAX_NOTES_LENGTH }
            }

    override fun afterWrite(
        write: SyncWrite,
        record: Inspection,
        previous: Inspection?,
    ) {
        setOfNotNull(record.itemId, previous?.itemId).forEach { itemId ->
            items.setLastInspectionDate(write, itemId, InspectionsTable.lastInspectionDate(itemId))
        }
    }

    private companion object {
        const val MAX_ANSWERS = 200
    }
}
