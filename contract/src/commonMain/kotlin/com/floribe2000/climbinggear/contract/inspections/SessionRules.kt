package com.floribe2000.climbinggear.contract.inspections

import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.Ids

/** What the app checks before starting a session and the server checks before accepting it. */
object SessionRules {
    const val MAX_TITLE_LENGTH = GearItemRules.MAX_SHORT_TEXT_LENGTH
    const val MAX_ITEMS = 1000

    /** Whether the items exist and belong to the owner of the session is not checked here. */
    fun problems(session: InspectionSession): Set<SessionProblem> =
        buildSet {
            if (!Ids.isValid(session.id)) add(SessionProblem.INVALID_ID)
            if (session.title.isBlank()) add(SessionProblem.TITLE_MISSING)
            if (session.title.length > MAX_TITLE_LENGTH ||
                session.notes.orEmpty().length > GearItemRules.MAX_NOTES_LENGTH
            ) {
                add(SessionProblem.TEXT_TOO_LONG)
            }
            if (session.itemIds.isEmpty()) add(SessionProblem.NO_ITEMS)
            if (session.itemIds.size > MAX_ITEMS) add(SessionProblem.TOO_MANY_ITEMS)
            if (!session.itemIds.all(Ids::isValid) || session.itemIds.distinct().size < session.itemIds.size) {
                add(SessionProblem.INVALID_ITEMS)
            }
        }
}

enum class SessionProblem {
    INVALID_ID,
    TITLE_MISSING,
    TEXT_TOO_LONG,
    NO_ITEMS,
    TOO_MANY_ITEMS,

    /** Malformed ids, or the same item twice. */
    INVALID_ITEMS,
}
