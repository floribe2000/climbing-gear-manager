package com.floribe2000.climbinggear.client.inventory.api

import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.TagIds

/**
 * The same for all items of one model, for example 12 identical quickdraws.
 *
 * Capital letters do not make a new model. Without brand and model, items with the same name belong together.
 */
val GearItem.modelKey: String
    get() {
        val names = listOfNotNull(brand, model).ifEmpty { listOf("", "", name.orEmpty()) }
        return (listOf(category.name) + names).joinToString("\n") { it.trim().lowercase() }
    }

/** A2 comes before A10. */
val itemsByTag: Comparator<ItemWithStatus> =
    compareBy<ItemWithStatus, String>(TagIds.naturalOrder) { it.item.tagId }.thenBy { it.item.createdAt }
