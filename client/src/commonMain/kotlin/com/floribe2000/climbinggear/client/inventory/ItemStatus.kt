package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.lazy.items
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.CheckRules
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate

/**
 * An item together with everything that follows from its dates.
 *
 * @property material null if this device does not know the material, for example before the first synchronisation
 * @property isMissingData a date is missing, so the app may not notice that something is due
 */
data class ItemWithStatus(
    val item: GearItem,
    val material: Material?,
    val status: DerivedStatus,
    val nextCheck: LocalDate?,
    val retireBy: LocalDate?,
    val isMissingData: Boolean,
) {
    /** An overdue check, for example, must not hide that the age is unknown as well. */
    val shownStatuses: Set<DerivedStatus>
        get() = if (isMissingData) setOf(status, DerivedStatus.MISSING_DATA) else setOf(status)
}

/** The most urgent status of all items, and whether data is missing for one of them. Empty if there are no items. */
internal fun List<ItemWithStatus>.combinedStatuses(): Set<DerivedStatus> =
    setOfNotNull(
        map { it.status }.minByOrNull(urgency::indexOf),
        DerivedStatus.MISSING_DATA.takeIf { any { it.isMissingData } },
    )

/** All items with everything that follows from their material and from the day. */
internal fun itemsWithStatus(
    inventory: InventoryRepository,
    materials: MaterialQueries,
    today: Today,
): Flow<List<ItemWithStatus>> =
    combine(inventory.items(), materials.materials(), today.updates()) { items, allMaterials, date ->
        items.map { it.withStatus(allMaterials, date) }
    }

/** The most urgent status comes first. */
internal val urgency =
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

internal fun GearItem.withStatus(
    materials: List<Material>,
    today: LocalDate,
): ItemWithStatus {
    val material =
        materials.find { it.id == materialId }
            ?: return ItemWithStatus(
                item = this,
                material = null,
                status = statusWithoutMaterial(),
                nextCheck = null,
                retireBy = null,
                isMissingData = condition != Condition.RETIRED,
            )
    return ItemWithStatus(
        item = this,
        material = material,
        status = CheckRules.status(this, material, today),
        nextCheck = CheckRules.nextCheckDate(this, material),
        retireBy = CheckRules.retireByDate(this, material),
        isMissingData = CheckRules.missingData(this, material),
    )
}

/** Without the material no date can be computed, but damaged gear must still be recognisable. */
private fun GearItem.statusWithoutMaterial() =
    when (condition) {
        Condition.RETIRED -> DerivedStatus.RETIRED
        Condition.DAMAGED -> DerivedStatus.DO_NOT_USE
        else -> DerivedStatus.MISSING_DATA
    }
