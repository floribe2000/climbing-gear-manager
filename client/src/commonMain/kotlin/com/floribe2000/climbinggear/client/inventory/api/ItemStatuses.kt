package com.floribe2000.climbinggear.client.inventory.api

import com.floribe2000.climbinggear.contract.inventory.CheckRules
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.contract.inventory.ItemComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * An item together with everything that follows from its dates.
 *
 * @property components the item itself, followed by its parts
 * @property isMissingData a date is missing, so the app may not notice that something is due
 */
data class ItemWithStatus(
    val item: GearItem,
    val components: List<ItemComponent>,
    val status: DerivedStatus,
    val nextCheck: LocalDate?,
    val isMissingData: Boolean,
) {
    /** What has to be replaced first, which can be a part. */
    private val firstToRetire = CheckRules.firstToRetire(components)

    val retireBy: LocalDate? get() = firstToRetire?.retireBy

    /** The part that has to be replaced at [retireBy], or null if that is the whole item. */
    val partToReplace: GearPart? get() = firstToRetire?.part

    /** Otherwise something that is not known can make it earlier. */
    val isRetireByCertain: Boolean get() = !isMissingData || components.none { it.isMissingData }

    /** Like [isRetireByCertain]. An unknown material may have to be checked more often. */
    val isNextCheckCertain: Boolean get() = components.none { it.material == null }

    /** An overdue check, for example, must not hide that the age is unknown as well. */
    val shownStatuses: Set<DerivedStatus>
        get() = if (isMissingData) setOf(status, DerivedStatus.MISSING_DATA) else setOf(status)

    /** The day that leads to this status, or null if it does not follow from a date. */
    fun dateOf(status: DerivedStatus): LocalDate? =
        when (status) {
            DerivedStatus.RETIRE_DUE, DerivedStatus.RETIRE_DUE_SOON -> retireBy
            DerivedStatus.CHECK_OVERDUE, DerivedStatus.CHECK_DUE_SOON -> nextCheck
            else -> null
        }
}

/** Which items need something, for example because a check is overdue. */
interface ItemStatuses {
    /**
     * The items of the chosen inventory, see `Inventories.chosen`. Emits again when the day changes, because a check
     * can become overdue, and when the user changes how early something counts as due soon.
     */
    fun itemsWithStatus(): Flow<List<ItemWithStatus>>

    /** Like [itemsWithStatus], but of the user and of all clubs together. */
    fun allItemsWithStatus(): Flow<List<ItemWithStatus>>
}

/** The most urgent status comes first. */
val statusesByUrgency =
    listOf(
        DerivedStatus.DO_NOT_USE,
        DerivedStatus.RETIRE_DUE,
        DerivedStatus.CHECK_OVERDUE,
        DerivedStatus.RETIRE_DUE_SOON,
        DerivedStatus.CHECK_DUE_SOON,
        DerivedStatus.MISSING_DATA,
        DerivedStatus.OK,
        DerivedStatus.RETIRED,
    )
