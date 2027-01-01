package com.floribe2000.climbinggear.contract.gearconfig

import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.core.Ids

/** What the editor checks before saving and the server checks before accepting. */
object MaterialRules {
    const val MAX_NAME_LENGTH = GearItemRules.MAX_SHORT_TEXT_LENGTH
    const val MAX_DESCRIPTION_LENGTH = 1_000

    fun problems(material: Material): Set<MaterialProblem> =
        buildSet {
            if (!Ids.isValid(material.id)) add(MaterialProblem.INVALID_ID)
            if (material.name.isBlank()) add(MaterialProblem.NAME_MISSING)
            if (material.name.length > MAX_NAME_LENGTH ||
                material.description.orEmpty().length > MAX_DESCRIPTION_LENGTH
            ) {
                add(MaterialProblem.TEXT_TOO_LONG)
            }
            val days =
                listOf(
                    material.checkIntervalDays,
                    material.wornCheckIntervalDays,
                    material.maxLifetimeFromManufactureDays,
                    material.maxLifetimeFromFirstUseDays,
                )
            if (days.any { it != null && it !in 1..GearItemRules.MAX_DAYS }) add(MaterialProblem.INVALID_DAYS)
        }
}

enum class MaterialProblem {
    INVALID_ID,
    NAME_MISSING,
    TEXT_TOO_LONG,
    INVALID_DAYS,
}
