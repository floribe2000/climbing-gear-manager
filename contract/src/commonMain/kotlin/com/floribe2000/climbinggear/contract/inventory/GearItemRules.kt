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
            if (!Ids.isValid(item.id) || !Ids.isValid(item.materialId)) add(GearItemProblem.INVALID_ID)
            if (!isValidTagId(item.tagId)) add(GearItemProblem.INVALID_TAG_ID)
            if (item.category == Category.UNKNOWN) add(GearItemProblem.UNKNOWN_CATEGORY)
            if (item.condition == Condition.UNKNOWN) add(GearItemProblem.UNKNOWN_CONDITION)
            if (!isValidDays(item.checkIntervalDaysOverride)) add(GearItemProblem.INVALID_CHECK_INTERVAL)
            if (!isValidDays(item.maxLifetimeFromManufactureDaysOverride)) add(GearItemProblem.INVALID_LIFETIME)
            if (hasFutureDate(item, today)) add(GearItemProblem.DATE_IN_FUTURE)
            if (!hasValidAttributes(item)) add(GearItemProblem.INVALID_ATTRIBUTES)
            if (hasTooLongText(item)) add(GearItemProblem.TEXT_TOO_LONG)
        }

    private fun isValidTagId(tagId: String) =
        tagId.isNotEmpty() && tagId.length <= MAX_TAG_ID_LENGTH && tagId == TagIds.normalise(tagId)

    private fun isValidDays(days: Int?) = days == null || days in 1..MAX_DAYS

    private fun hasFutureDate(
        item: GearItem,
        today: LocalDate,
    ) = listOfNotNull(item.purchaseDate, item.manufactureDate, item.firstUseDate, item.retiredAt)
        .any { it > latestDate(today) }

    private fun hasValidAttributes(item: GearItem) =
        item.attributes.size <= MAX_ATTRIBUTES &&
            item.attributes.all { (key, value) -> maxOf(key.length, value.length) <= MAX_SHORT_TEXT_LENGTH } &&
            AttributeSchema.invalidKeys(item.category, item.attributes).isEmpty()

    private fun hasTooLongText(item: GearItem) =
        listOfNotNull(
            item.brand,
            item.model,
            item.name,
            item.manufacturerSerial,
            item.retiredReason,
        ).any { it.length > MAX_SHORT_TEXT_LENGTH } ||
            item.notes.orEmpty().length > MAX_NOTES_LENGTH
}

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
    TEXT_TOO_LONG,
}
