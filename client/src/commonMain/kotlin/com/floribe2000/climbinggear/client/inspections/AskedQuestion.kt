package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart

/** @property part what the question is about, or null for the item itself */
internal data class AskedQuestion(
    val question: ChecklistQuestion,
    val part: GearPart? = null,
) {
    /** Two parts of an item can have the same questions. */
    val key: String = answerKey(question.id, part?.id)
}

internal val InspectionAnswer.key: String get() = answerKey(questionId, partId)

private fun answerKey(
    questionId: String,
    partId: String?,
) = if (partId == null) questionId else "$partId/$questionId"

/** What is asked in a check: first about the item itself, then about each of its parts. */
internal fun List<ChecklistQuestion>.about(item: GearItem): List<AskedQuestion> {
    fun of(category: Category) = filter { it.category == category && it.isAsked }

    return of(item.category).map { AskedQuestion(it) } +
        item.parts.flatMap { part -> of(part.category).map { AskedQuestion(it, part) } }
}

/** What a newer app has added cannot be shown. */
private val ChecklistQuestion.isAsked get() = !archived && type != QuestionType.UNKNOWN

/**
 * Which part of this item is the same as which part of the [other] one, by id, or null if they do not have the same
 * parts. The order does not matter, because the user can change it.
 */
internal fun GearItem.partsLike(other: GearItem): Map<String, String>? {
    val (own, others) = listOf(this, other).map { item -> item.parts.sortedBy { it.kind } }
    return own.zip(others) { mine, same -> mine.id to same.id }.toMap().takeIf {
        own.map { it.kind } ==
            others.map { it.kind }
    }
}

/** Capital letters do not make another part. */
private val GearPart.kind: String get() = "${category.name} ${name.trim().lowercase()}"
