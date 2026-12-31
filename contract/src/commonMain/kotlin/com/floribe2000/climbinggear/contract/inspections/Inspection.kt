package com.floribe2000.climbinggear.contract.inspections

import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.core.FallbackEnumSerializer
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.SyncEntity
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable(with = InspectionOutcomeSerializer::class)
enum class InspectionOutcome {
    PASS,
    PASS_WITH_WEAR,
    FAIL,
    RETIRE,

    /** From a newer app version. Can be displayed, but not chosen. */
    UNKNOWN,
}

internal object InspectionOutcomeSerializer :
    FallbackEnumSerializer<InspectionOutcome>(
        "InspectionOutcome",
        InspectionOutcome.entries,
        InspectionOutcome.UNKNOWN,
    )

/**
 * One item checked once. "Mark as checked" creates one with [InspectionOutcome.PASS] and no answers.
 *
 * The client sends only the inspection. The server changes the item with [InspectionRules.apply] when it accepts it.
 *
 * @property owner the owner of the item, not the person who checked it
 * @property sessionId the session it was part of, or null if the item was checked on its own
 * @property inspectorId the user who checked the item. The server only accepts the signed-in user here.
 * @property resultingCondition suggested by [InspectionRules.conditionAfter], but the user has the last word
 */
@Serializable
data class Inspection(
    override val id: String,
    override val owner: OwnerRef,
    val itemId: String,
    val sessionId: String? = null,
    val inspectedAt: LocalDate,
    val inspectorId: String,
    val outcome: InspectionOutcome,
    val resultingCondition: Condition,
    val notes: String? = null,
    val answers: List<InspectionAnswer> = emptyList(),
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : OwnedRecord {
    companion object {
        val ENTITY = SyncEntity("inspection", immutable = setOf("itemId", "inspectorId"))
    }
}

/**
 * One answered question. At most one value is set, matching the type of the question.
 *
 * @property questionTextSnapshot the wording the user saw. Keeps old inspections readable after the question changed.
 * @property valueChoice the text of the choice as the user saw it, for the same reason
 * @property failed whether this answer made the check fail, for the same reason, see [InspectionRules.isFailing]
 * @property partId the part of the item that the question was about, or null for the item itself
 * @property partNameSnapshot the name of the part at that time
 */
@Serializable
data class InspectionAnswer(
    val questionId: String,
    val questionTextSnapshot: String,
    val valueBool: Boolean? = null,
    val valueNumber: Double? = null,
    val valueText: String? = null,
    val valueChoice: String? = null,
    val failed: Boolean = false,
    val partId: String? = null,
    val partNameSnapshot: String? = null,
)

/**
 * One run through several items, for example the annual check. How far it is follows from the inspections that name it.
 *
 * @property finishedAt null while there is something left to do
 * @property itemIds what was selected when the session was started; later changes to a kit do not affect it
 */
@Serializable
data class InspectionSession(
    override val id: String,
    override val owner: OwnerRef,
    val title: String,
    val startedAt: Instant,
    val finishedAt: Instant? = null,
    val itemIds: List<String> = emptyList(),
    val notes: String? = null,
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : OwnedRecord {
    companion object {
        val ENTITY = SyncEntity("session")
    }
}
