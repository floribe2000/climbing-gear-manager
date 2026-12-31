package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.inspections.api.Inspections
import com.floribe2000.climbinggear.client.inspections.api.Sessions
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.Condition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** A retired item stays retired, and an unknown condition comes from a newer app that knows better. */
internal val Condition.canBeChecked get() = this != Condition.RETIRED && this != Condition.UNKNOWN

/**
 * An item of a session.
 *
 * @property inspection the newest one of the item in this session, or null if there is none yet
 */
internal data class SessionItem(
    val row: ItemWithStatus,
    val inspection: Inspection?,
) {
    /** Something that was retired in the meantime needs no check any more. */
    val isOpen: Boolean get() = inspection == null && row.item.condition.canBeChecked
}

/**
 * How far a session is. Nothing of this is stored, so it is also right after two devices have worked on the session.
 *
 * @property items in the order in which they are checked, without those that were deleted since
 */
internal data class SessionProgress(
    val session: InspectionSession,
    val items: List<SessionItem>,
) {
    val done: Int = items.count { it.inspection != null }

    /** How many items have to be checked, or were. */
    val total: Int = done + items.count { it.isOpen }

    val open: Int get() = total - done

    /** How often each outcome occurred, without those that did not. The good ones come first. */
    val outcomes: Map<InspectionOutcome, Int>
        get() {
            val counts = items.mapNotNull { it.inspection?.outcome }.groupingBy { it }.eachCount()
            return counts.keys.sorted().associateWith(counts::getValue)
        }

    /** The item to check after [itemId], or the first one. Starts again with the items that were skipped. */
    fun nextOpen(itemId: String? = null): String? {
        val position = items.indexOfFirst { it.row.item.id == itemId }
        val order = items.drop(position + 1) + items.take(position.coerceAtLeast(0))
        return order
            .firstOrNull { it.isOpen }
            ?.row
            ?.item
            ?.id
    }
}

/** All sessions, the newest first. */
internal fun sessionsWithProgress(
    sessions: Sessions,
    inspections: Inspections,
    statuses: ItemStatuses,
): Flow<List<SessionProgress>> =
    combine(
        sessions.sessions(),
        inspections.inspections(),
        statuses.allItemsWithStatus(),
    ) { allSessions, allInspections, allItems ->
        val itemsById = allItems.associateBy { it.item.id }
        val bySession = allInspections.groupBy { it.sessionId }
        allSessions.map { progress(it, itemsById, bySession[it.id].orEmpty()) }
    }

/** @param inspections those of this session */
internal fun progress(
    session: InspectionSession,
    itemsById: Map<String, ItemWithStatus>,
    inspections: List<Inspection>,
): SessionProgress {
    // Of several, the last one stays in the map.
    val byItem = inspections.sortedWith(InspectionRules.chronological).associateBy { it.itemId }
    return SessionProgress(
        session,
        session.itemIds.mapNotNull { id -> itemsById[id]?.let { SessionItem(it, byItem[id]) } },
    )
}
