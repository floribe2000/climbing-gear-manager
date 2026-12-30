package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.account.api.Settings
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.statusesByUrgency
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.CheckRules
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate

/** The most urgent status of all items, and whether data is missing for one of them. Empty if there are no items. */
internal fun List<ItemWithStatus>.combinedStatuses(): Set<DerivedStatus> =
    setOfNotNull(
        map { it.status }.minByOrNull(statusesByUrgency::indexOf),
        DerivedStatus.MISSING_DATA.takeIf { any { it.isMissingData } },
    )

internal class LocalItemStatuses(
    private val inventory: Inventory,
    private val materials: MaterialQueries,
    private val today: Today,
    private val settings: Settings,
) : ItemStatuses {
    override fun itemsWithStatus() = withStatus(inventory.items())

    override fun allItemsWithStatus() = withStatus(inventory.allItems())

    private fun withStatus(items: Flow<List<GearItem>>): Flow<List<ItemWithStatus>> =
        combine(
            items,
            materials.materials(),
            today.updates(),
            settings.dueSoonWindowDays,
        ) { all, allMaterials, date, dueSoonWindowDays ->
            all.map { it.withStatus(allMaterials, date, dueSoonWindowDays) }
        }
}

/** The item with everything that follows from its material, from the day and from the settings of the user. */
internal fun GearItem.withStatus(
    materials: List<Material>,
    today: LocalDate,
    dueSoonWindowDays: Int,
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
        status = CheckRules.status(this, material, today, dueSoonWindowDays),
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
