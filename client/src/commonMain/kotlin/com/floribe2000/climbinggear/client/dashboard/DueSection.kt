package com.floribe2000.climbinggear.client.dashboard

import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.statusesByUrgency
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.TagIds
import kotlinx.datetime.LocalDate

/** All items that need the same thing from the user, the most urgent one first. Never empty. */
internal data class DueSection(
    val status: DerivedStatus,
    val items: List<ItemWithStatus>,
)

private val statusesWithoutAction = setOf(DerivedStatus.OK, DerivedStatus.RETIRED)

/** The most urgent section comes first. An item can be in two of them, because a date can be missing as well. */
internal fun List<ItemWithStatus>.dueSections(): List<DueSection> =
    (statusesByUrgency - statusesWithoutAction).mapNotNull { status ->
        filter { status in it.shownStatuses }
            .sortedWith(orderIn(status))
            .takeIf { it.isNotEmpty() }
            ?.let { DueSection(status, it) }
    }

private fun orderIn(status: DerivedStatus): Comparator<ItemWithStatus> =
    compareBy<ItemWithStatus, LocalDate?>(nullsLast()) {
        when (status) {
            DerivedStatus.RETIRE_DUE, DerivedStatus.RETIRE_DUE_SOON -> it.retireBy
            DerivedStatus.CHECK_OVERDUE, DerivedStatus.CHECK_DUE_SOON -> it.nextCheck
            else -> null
        }
    }.thenBy(TagIds.naturalOrder) { it.item.tagId }
