package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.core.Ids

/** What the editor checks before saving and the server checks before accepting. */
object KitRules {
    const val MAX_NAME_LENGTH = GearItemRules.MAX_SHORT_TEXT_LENGTH
    const val MAX_DESCRIPTION_LENGTH = GearItemRules.MAX_NOTES_LENGTH
    const val MAX_ITEMS = 1000

    /**
     * Whether the items exist and belong to the owner of the kit is not checked here.
     *
     * @param before the kit before an edit, or null for a new one. Problems it already had are not reported, see
     * [GearItemRules.problems].
     */
    fun problems(
        kit: Kit,
        before: Kit? = null,
    ): Set<KitProblem> = allProblems(kit) - before?.let(::allProblems).orEmpty()

    private fun allProblems(kit: Kit): Set<KitProblem> =
        buildSet {
            if (!Ids.isValid(kit.id)) add(KitProblem.INVALID_ID)
            if (kit.name.isBlank()) add(KitProblem.NAME_MISSING)
            if (kit.name.length > MAX_NAME_LENGTH || kit.description.orEmpty().length > MAX_DESCRIPTION_LENGTH) {
                add(KitProblem.TEXT_TOO_LONG)
            }
            if (kit.itemIds.size > MAX_ITEMS) add(KitProblem.TOO_MANY_ITEMS)
            if (!kit.itemIds.all(Ids::isValid) || kit.itemIds.distinct().size < kit.itemIds.size) {
                add(KitProblem.INVALID_ITEMS)
            }
        }
}

enum class KitProblem {
    INVALID_ID,
    NAME_MISSING,
    TEXT_TOO_LONG,
    TOO_MANY_ITEMS,

    /** Malformed ids, or the same item twice. */
    INVALID_ITEMS,
}
