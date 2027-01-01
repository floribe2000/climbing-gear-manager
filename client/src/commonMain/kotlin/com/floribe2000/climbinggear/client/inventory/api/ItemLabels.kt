package com.floribe2000.climbinggear.client.inventory.api

import androidx.compose.runtime.Composable
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_category_belay_device
import com.floribe2000.climbinggear.client.resources.inventory_category_carabiner
import com.floribe2000.climbinggear.client.resources.inventory_category_crampons
import com.floribe2000.climbinggear.client.resources.inventory_category_harness
import com.floribe2000.climbinggear.client.resources.inventory_category_helmet
import com.floribe2000.climbinggear.client.resources.inventory_category_ice_screw
import com.floribe2000.climbinggear.client.resources.inventory_category_ice_tool
import com.floribe2000.climbinggear.client.resources.inventory_category_other
import com.floribe2000.climbinggear.client.resources.inventory_category_protection
import com.floribe2000.climbinggear.client.resources.inventory_category_quickdraw
import com.floribe2000.climbinggear.client.resources.inventory_category_rope
import com.floribe2000.climbinggear.client.resources.inventory_category_sling
import com.floribe2000.climbinggear.client.resources.inventory_category_unknown
import com.floribe2000.climbinggear.client.resources.inventory_category_via_ferrata_set
import com.floribe2000.climbinggear.client.resources.inventory_condition_damaged
import com.floribe2000.climbinggear.client.resources.inventory_condition_good
import com.floribe2000.climbinggear.client.resources.inventory_condition_new
import com.floribe2000.climbinggear.client.resources.inventory_condition_retired
import com.floribe2000.climbinggear.client.resources.inventory_condition_unknown
import com.floribe2000.climbinggear.client.resources.inventory_condition_worn
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import org.jetbrains.compose.resources.stringResource

@Suppress("CyclomaticComplexMethod") // It is only a list.
@Composable
fun categoryLabel(category: Category): String =
    stringResource(
        when (category) {
            Category.ROPE -> Res.string.inventory_category_rope
            Category.SLING -> Res.string.inventory_category_sling
            Category.HARNESS -> Res.string.inventory_category_harness
            Category.HELMET -> Res.string.inventory_category_helmet
            Category.CARABINER -> Res.string.inventory_category_carabiner
            Category.QUICKDRAW -> Res.string.inventory_category_quickdraw
            Category.BELAY_DEVICE -> Res.string.inventory_category_belay_device
            Category.PROTECTION -> Res.string.inventory_category_protection
            Category.ICE_SCREW -> Res.string.inventory_category_ice_screw
            Category.CRAMPONS -> Res.string.inventory_category_crampons
            Category.ICE_TOOL -> Res.string.inventory_category_ice_tool
            Category.VIA_FERRATA_SET -> Res.string.inventory_category_via_ferrata_set
            Category.OTHER -> Res.string.inventory_category_other
            Category.UNKNOWN -> Res.string.inventory_category_unknown
        },
    )

@Composable
fun conditionLabel(condition: Condition): String =
    stringResource(
        when (condition) {
            Condition.NEW -> Res.string.inventory_condition_new
            Condition.GOOD -> Res.string.inventory_condition_good
            Condition.WORN -> Res.string.inventory_condition_worn
            Condition.DAMAGED -> Res.string.inventory_condition_damaged
            Condition.RETIRED -> Res.string.inventory_condition_retired
            Condition.UNKNOWN -> Res.string.inventory_condition_unknown
        },
    )

/** What the user calls the item: its own name, else brand and model, else the category. */
@Composable
fun itemTitle(item: GearItem): String = item.name ?: modelTitle(item)

/** Brand and model. If both are unknown, the name or else the category. */
@Composable
fun modelTitle(item: GearItem): String =
    listOfNotNull(item.brand, item.model).joinToString(" ").ifEmpty { null } ?: item.name
        ?: categoryLabel(item.category)
