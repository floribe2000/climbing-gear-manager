package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.core.Ids
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** What the editor checks before saving and the server checks before accepting. */
object GearItemRules {
    const val MAX_TAG_ID_LENGTH = 32
    const val MAX_SHORT_TEXT_LENGTH = 200
    const val MAX_NOTES_LENGTH = 10_000
    const val MAX_ATTRIBUTES = 50
    const val MAX_PARTS = 10
    const val MAX_PART_NOTES_LENGTH = 1_000

    /** About 100 years; larger numbers are typing errors and could overflow a date. */
    const val MAX_DAYS = 36_500

    /**
     * @param before the item before an edit, or null for a new one. Problems it already had are not reported: they come
     * from a newer app version and must not keep the user of an older one from changing something else.
     */
    fun problems(
        item: GearItem,
        today: LocalDate,
        before: GearItem? = null,
    ): Set<GearItemProblem> = allProblems(item, today) - before?.let { allProblems(it, today) }.orEmpty()

    /** One day of tolerance, because it can already be tomorrow where the user is. */
    fun latestDate(today: LocalDate): LocalDate = today.plus(1, DateTimeUnit.DAY)

    private fun allProblems(
        item: GearItem,
        today: LocalDate,
    ): Set<GearItemProblem> =
        buildSet {
            if (!hasValidIds(item)) add(GearItemProblem.INVALID_ID)
            if (!item.allTagIds.all(::isValidTagId)) add(GearItemProblem.INVALID_TAG_ID)
            if (hasUnknownCategory(item)) add(GearItemProblem.UNKNOWN_CATEGORY)
            if (item.condition == Condition.UNKNOWN) add(GearItemProblem.UNKNOWN_CONDITION)
            if (!isValidDays(item.checkIntervalDaysOverride)) add(GearItemProblem.INVALID_CHECK_INTERVAL)
            if (!hasValidLifetimes(item)) add(GearItemProblem.INVALID_LIFETIME)
            if (hasFutureDate(item, today)) add(GearItemProblem.DATE_IN_FUTURE)
            if (!hasValidAttributes(item)) add(GearItemProblem.INVALID_ATTRIBUTES)
            if (!hasValidParts(item.parts)) add(GearItemProblem.INVALID_PARTS)
            if (hasTooLongText(item)) add(GearItemProblem.TEXT_TOO_LONG)
        }

    private fun hasValidIds(item: GearItem) =
        (listOf(item.id, item.materialId) + item.parts.flatMap { listOf(it.id, it.materialId) }).all(Ids::isValid)

    private fun isValidTagId(tagId: String) =
        tagId.isNotEmpty() && tagId.length <= MAX_TAG_ID_LENGTH && tagId == TagIds.normalise(tagId)

    private fun hasUnknownCategory(item: GearItem) =
        item.category == Category.UNKNOWN || item.parts.any { it.category == Category.UNKNOWN }

    private fun isValidDays(days: Int?) = days == null || days in 1..MAX_DAYS

    private fun hasValidLifetimes(item: GearItem) =
        isValidDays(item.maxLifetimeFromManufactureDaysOverride) &&
            item.parts.all { isValidDays(it.maxLifetimeFromManufactureDaysOverride) }

    private fun hasValidParts(parts: List<GearPart>) =
        parts.size <= MAX_PARTS && parts.none { it.name.isBlank() } && parts.distinctBy { it.id }.size == parts.size

    private fun hasFutureDate(
        item: GearItem,
        today: LocalDate,
    ) = item.dates.any { it > latestDate(today) }

    private fun hasValidAttributes(item: GearItem) =
        item.attributes.size <= MAX_ATTRIBUTES &&
            item.attributes.all { (key, value) -> maxOf(key.length, value.length) <= MAX_SHORT_TEXT_LENGTH } &&
            AttributeSchema.invalidKeys(item.category, item.attributes).isEmpty()

    private fun hasTooLongText(item: GearItem) =
        (
            listOfNotNull(item.brand, item.model, item.name, item.manufacturerSerial, item.retiredReason) +
                item.parts.flatMap { listOfNotNull(it.name, it.manufacturerSerial) }
        ).any { it.length > MAX_SHORT_TEXT_LENGTH } ||
            item.notes.orEmpty().length > MAX_NOTES_LENGTH ||
            item.parts.any { it.notes.orEmpty().length > MAX_PART_NOTES_LENGTH }
}

/** All dates that somebody entered for the item and its parts. */
val GearItem.dates: List<LocalDate>
    get() =
        listOfNotNull(purchaseDate, manufactureDate, firstUseDate, retiredAt) +
            parts.flatMap { listOfNotNull(it.manufactureDate, it.firstUseDate) }

/** The id of the item itself, followed by those of the parts that have one. */
val GearItem.allTagIds: List<String> get() = listOf(tagId) + parts.mapNotNull { it.tagId }

/** What the item and its parts are made of, each material once. */
val GearItem.materialIds: Set<String> get() = setOf(materialId) + parts.map { it.materialId }

enum class GearItemProblem {
    INVALID_ID,

    /** Empty, too long or not normalised. */
    INVALID_TAG_ID,
    UNKNOWN_CATEGORY,
    UNKNOWN_CONDITION,
    INVALID_CHECK_INTERVAL,
    INVALID_LIFETIME,
    DATE_IN_FUTURE,
    INVALID_ATTRIBUTES,

    /** Too many, without a name, or two with the same id. */
    INVALID_PARTS,
    TEXT_TOO_LONG,
}
