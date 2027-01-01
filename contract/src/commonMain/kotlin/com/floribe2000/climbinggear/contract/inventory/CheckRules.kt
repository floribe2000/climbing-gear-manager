package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.contract.gearconfig.Material
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** What an item needs from its owner right now. Always computed, never stored. */
enum class DerivedStatus {
    OK,
    CHECK_DUE_SOON,
    CHECK_OVERDUE,
    RETIRE_DUE_SOON,
    RETIRE_DUE,
    DO_NOT_USE,
    RETIRED,

    /** Nothing is known to be due, but a date needed to be sure is missing. */
    MISSING_DATA,
}

/**
 * What ages on its own: the item itself, or one of its parts.
 *
 * @property part null for the item itself
 * @property material null if it is not known, for example before the first synchronisation
 * @property retireBy the day on which it has to be taken out of service, or null if there is no limit or it is not
 * known
 * @property isMissingData it may have to be taken out of service earlier than [retireBy] says, because a date or the
 * material is not known
 */
data class ItemComponent(
    val part: GearPart?,
    val material: Material?,
    val retireBy: LocalDate?,
    val isMissingData: Boolean,
)

/**
 * Computes when an item has to be checked and when it has to be taken out of service.
 *
 * All functions need the materials of the item and of its parts. Others in the list do not matter.
 */
object CheckRules {
    /**
     * The day by which the item has to be checked, or null if it is retired, no date to count from is known, or none of
     * its materials is.
     */
    fun nextCheckDate(
        item: GearItem,
        materials: List<Material>,
    ): LocalDate? {
        if (item.condition == Condition.RETIRED) return null
        val base = item.lastInspectionDate ?: item.firstUseDate ?: item.purchaseDate ?: return null
        val known = components(item, materials).mapNotNull { it.material }
        return known.minOfOrNull { checkIntervalDays(item, it) }?.let { base.plusDays(it) }
    }

    /** What has to be taken out of service first, or null if there is no limit or it is not known. */
    fun firstToRetire(components: List<ItemComponent>): ItemComponent? =
        components.filter { it.retireBy != null }.minByOrNull { it.retireBy!! }

    /** The item itself, followed by its parts. */
    fun components(
        item: GearItem,
        materials: List<Material>,
    ): List<ItemComponent> {
        fun component(
            part: GearPart?,
            materialId: String,
            manufactureDate: LocalDate?,
            firstUseDate: LocalDate?,
            lifetimeOverride: Int?,
        ): ItemComponent {
            val material = materials.find { it.id == materialId } ?: return ItemComponent(part, null, null, true)
            val lifetime = lifetimeOverride ?: material.maxLifetimeFromManufactureDays
            val lifetimeInUse = material.maxLifetimeFromFirstUseDays
            // In use, although nobody entered since when.
            val lacksFirstUseDate = firstUseDate == null && item.condition != Condition.NEW
            return ItemComponent(
                part = part,
                material = material,
                retireBy =
                    listOfNotNull(
                        lifetime?.let { manufactureDate?.plusDays(it) },
                        lifetimeInUse?.let { firstUseDate?.plusDays(it) },
                    ).minOrNull(),
                isMissingData =
                    (lifetime != null && manufactureDate == null) || (lifetimeInUse != null && lacksFirstUseDate),
            )
        }

        val itself =
            component(
                part = null,
                materialId = item.materialId,
                manufactureDate = item.manufactureDate,
                firstUseDate = item.firstUseDate,
                lifetimeOverride = item.maxLifetimeFromManufactureDaysOverride,
            )
        return listOf(itself) +
            item.parts.map {
                component(
                    part = it,
                    materialId = it.materialId,
                    manufactureDate = it.manufactureDate,
                    firstUseDate = it.firstUseDate,
                    lifetimeOverride = it.maxLifetimeFromManufactureDaysOverride,
                )
            }
    }

    /**
     * The most urgent thing to say about the item. The order of the cases is their precedence.
     *
     * @param dueSoonWindowDays chosen by the user, see `UserSettings`
     */
    fun status(
        item: GearItem,
        materials: List<Material>,
        today: LocalDate,
        dueSoonWindowDays: Int,
    ): DerivedStatus {
        val nextCheck = nextCheckDate(item, materials)
        val retireBy = firstToRetire(components(item, materials))?.retireBy
        val soon = today.plusDays(dueSoonWindowDays)
        return when {
            item.condition == Condition.RETIRED -> DerivedStatus.RETIRED
            item.condition == Condition.DAMAGED -> DerivedStatus.DO_NOT_USE
            retireBy != null && retireBy <= today -> DerivedStatus.RETIRE_DUE
            nextCheck != null && nextCheck < today -> DerivedStatus.CHECK_OVERDUE
            retireBy != null && retireBy <= soon -> DerivedStatus.RETIRE_DUE_SOON
            nextCheck != null && nextCheck <= soon -> DerivedStatus.CHECK_DUE_SOON
            missingData(item, materials) -> DerivedStatus.MISSING_DATA
            else -> DerivedStatus.OK
        }
    }

    /**
     * Whether a rule cannot be evaluated. Shown next to the status, because an overdue check must not hide that the
     * item's age is unknown as well.
     */
    fun missingData(
        item: GearItem,
        materials: List<Material>,
    ): Boolean =
        when (item.condition) {
            Condition.RETIRED -> false

            // Possibly something that forbids using the item, so it must not be reported as fine.
            Condition.UNKNOWN -> true

            else -> nextCheckDate(item, materials) == null || components(item, materials).any { it.isMissingData }
        }

    /**
     * Worn gear is checked after half of the regular interval, unless the material says otherwise. If the item has an
     * interval of its own, the shorter one of both rules counts. Wear never makes the interval longer.
     */
    private fun checkIntervalDays(
        item: GearItem,
        material: Material,
    ): Int {
        val override = item.checkIntervalDaysOverride
        val regular = override ?: material.checkIntervalDays
        if (item.condition != Condition.WORN) return regular
        val half = (regular / 2).takeIf { override != null || material.wornCheckIntervalDays == null }
        return listOfNotNull(material.wornCheckIntervalDays, half, regular).min().coerceAtLeast(1)
    }
}

private fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)
