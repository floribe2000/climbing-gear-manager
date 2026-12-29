package com.floribe2000.climbinggear.contract

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal const val ITEM_ID = "123e4567-e89b-42d3-a456-426614174000"
internal const val MATERIAL_ID = "123e4567-e89b-42d3-a456-426614174001"
internal val timestamp: Instant = Instant.parse("2026-12-29T10:00:00Z")

internal fun date(iso: String): LocalDate = LocalDate.parse(iso)

/** An unlimited material that is checked every 100 days. */
internal val metal = Material(id = MATERIAL_ID, name = "Aluminium", checkIntervalDays = 100, updatedAt = timestamp)

internal val carabiner =
    GearItem(
        id = ITEM_ID,
        owner = OwnerRef.user("u1"),
        tagId = "A12",
        category = Category.CARABINER,
        materialId = MATERIAL_ID,
        condition = Condition.GOOD,
        createdAt = timestamp,
        updatedAt = timestamp,
    )
