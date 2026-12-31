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

/** Computes when an item has to be checked and when it has to be taken out of service. */
object CheckRules {
    /** The day by which the item has to be checked, or null if it is retired or no date to count from is known. */
    fun nextCheckDate(
        item: GearItem,
        material: Material,
    ): LocalDate? {
        if (item.condition == Condition.RETIRED) return null
        val base = item.lastInspectionDate ?: item.firstUseDate ?: item.purchaseDate ?: return null
        return base.plusDays(checkIntervalDays(item, material))
    }

    /** The day on which the item has to be taken out of service, or null if there is no limit or it is not known. */
    fun retireByDate(
        item: GearItem,
        material: Material,
    ): LocalDate? =
        listOfNotNull(
            lifetimeFromManufacture(item, material)?.let { item.manufactureDate?.plusDays(it) },
            material.maxLifetimeFromFirstUseDays?.let { item.firstUseDate?.plusDays(it) },
        ).minOrNull()

    /**
     * The most urgent thing to say about the item. The order of the cases is their precedence.
     *
     * @param dueSoonWindowDays chosen by the user, see `UserSettings`
     */
    fun status(
        item: GearItem,
        material: Material,
        today: LocalDate,
        dueSoonWindowDays: Int,
    ): DerivedStatus {
        val nextCheck = nextCheckDate(item, material)
        val retireBy = retireByDate(item, material)
        val soon = today.plusDays(dueSoonWindowDays)
        return when {
            item.condition == Condition.RETIRED -> DerivedStatus.RETIRED
            item.condition == Condition.DAMAGED -> DerivedStatus.DO_NOT_USE
            retireBy != null && retireBy <= today -> DerivedStatus.RETIRE_DUE
            nextCheck != null && nextCheck < today -> DerivedStatus.CHECK_OVERDUE
            retireBy != null && retireBy <= soon -> DerivedStatus.RETIRE_DUE_SOON
            nextCheck != null && nextCheck <= soon -> DerivedStatus.CHECK_DUE_SOON
            missingData(item, material) -> DerivedStatus.MISSING_DATA
            else -> DerivedStatus.OK
        }
    }

    /**
     * Whether a rule cannot be evaluated. Shown next to the status, because an overdue check must not hide that the
     * item's age is unknown as well.
     */
    fun missingData(
        item: GearItem,
        material: Material,
    ): Boolean =
        when (item.condition) {
            Condition.RETIRED -> {
                false
            }

            // Possibly something that forbids using the item, so it must not be reported as fine.
            Condition.UNKNOWN -> {
                true
            }

            else -> {
                nextCheckDate(item, material) == null ||
                    (lifetimeFromManufacture(item, material) != null && item.manufactureDate == null) ||
                    lacksFirstUseDate(item, material)
            }
        }

    /** The lifetime counts from the first use, and the item is in use although nobody entered since when. */
    private fun lacksFirstUseDate(
        item: GearItem,
        material: Material,
    ): Boolean =
        material.maxLifetimeFromFirstUseDays != null && item.firstUseDate == null && item.condition != Condition.NEW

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

    private fun lifetimeFromManufacture(
        item: GearItem,
        material: Material,
    ): Int? = item.maxLifetimeFromManufactureDaysOverride ?: material.maxLifetimeFromManufactureDays

    private fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)
}
