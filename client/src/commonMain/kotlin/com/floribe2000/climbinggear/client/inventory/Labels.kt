package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.SignalColor
import com.floribe2000.climbinggear.client.core.ui.signalColors
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_decimal_separator
import com.floribe2000.climbinggear.client.resources.inventory_attribute_gate_type
import com.floribe2000.climbinggear.client.resources.inventory_attribute_rope_diameter
import com.floribe2000.climbinggear.client.resources.inventory_attribute_rope_length
import com.floribe2000.climbinggear.client.resources.inventory_attribute_sling_length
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
import com.floribe2000.climbinggear.client.resources.inventory_gate_screw
import com.floribe2000.climbinggear.client.resources.inventory_gate_solid
import com.floribe2000.climbinggear.client.resources.inventory_gate_triple_lock
import com.floribe2000.climbinggear.client.resources.inventory_gate_twist_lock
import com.floribe2000.climbinggear.client.resources.inventory_gate_wire
import com.floribe2000.climbinggear.client.resources.inventory_status_check_due_soon
import com.floribe2000.climbinggear.client.resources.inventory_status_check_overdue
import com.floribe2000.climbinggear.client.resources.inventory_status_do_not_use
import com.floribe2000.climbinggear.client.resources.inventory_status_missing_data
import com.floribe2000.climbinggear.client.resources.inventory_status_ok
import com.floribe2000.climbinggear.client.resources.inventory_status_retire_due
import com.floribe2000.climbinggear.client.resources.inventory_status_retire_due_soon
import com.floribe2000.climbinggear.client.resources.inventory_status_retired
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearItem
import org.jetbrains.compose.resources.stringResource

@Suppress("CyclomaticComplexMethod") // It is only a list.
@Composable
internal fun categoryLabel(category: Category): String =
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
internal fun conditionLabel(condition: Condition): String =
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

/** The keys come from `AttributeSchema`. Without a translation the key is better than nothing. */
@Composable
internal fun attributeLabel(key: String): String =
    when (key) {
        "rope.lengthM" -> stringResource(Res.string.inventory_attribute_rope_length)
        "rope.diameterMm" -> stringResource(Res.string.inventory_attribute_rope_diameter)
        "sling.lengthCm" -> stringResource(Res.string.inventory_attribute_sling_length)
        "carabiner.gateType" -> stringResource(Res.string.inventory_attribute_gate_type)
        else -> key
    }

@Composable
internal fun attributeValueLabel(value: String): String =
    when (value) {
        "SOLID" -> stringResource(Res.string.inventory_gate_solid)
        "WIRE" -> stringResource(Res.string.inventory_gate_wire)
        "SCREW" -> stringResource(Res.string.inventory_gate_screw)
        "TWIST_LOCK" -> stringResource(Res.string.inventory_gate_twist_lock)
        "TRIPLE_LOCK" -> stringResource(Res.string.inventory_gate_triple_lock)
        else -> decimalLabel(value)
    }

/** Numbers are stored with a point in every language. */
@Composable
private fun decimalLabel(value: String): String =
    if (value.toDoubleOrNull() == null) value else value.replace(".", stringResource(Res.string.core_decimal_separator))

@Composable
internal fun statusLabel(status: DerivedStatus): String =
    stringResource(
        when (status) {
            DerivedStatus.OK -> Res.string.inventory_status_ok
            DerivedStatus.CHECK_DUE_SOON -> Res.string.inventory_status_check_due_soon
            DerivedStatus.CHECK_OVERDUE -> Res.string.inventory_status_check_overdue
            DerivedStatus.RETIRE_DUE_SOON -> Res.string.inventory_status_retire_due_soon
            DerivedStatus.RETIRE_DUE -> Res.string.inventory_status_retire_due
            DerivedStatus.DO_NOT_USE -> Res.string.inventory_status_do_not_use
            DerivedStatus.RETIRED -> Res.string.inventory_status_retired
            DerivedStatus.MISSING_DATA -> Res.string.inventory_status_missing_data
        },
    )

@Composable
private fun statusColor(status: DerivedStatus): SignalColor =
    with(MaterialTheme.signalColors) {
        when (status) {
            DerivedStatus.OK -> fine
            DerivedStatus.CHECK_DUE_SOON, DerivedStatus.RETIRE_DUE_SOON, DerivedStatus.MISSING_DATA -> soon
            DerivedStatus.CHECK_OVERDUE, DerivedStatus.RETIRE_DUE, DerivedStatus.DO_NOT_USE -> urgent
            DerivedStatus.RETIRED -> neutral
        }
    }

@Composable
internal fun StatusChip(status: DerivedStatus) {
    val color = statusColor(status)
    Surface(color = color.container, contentColor = color.content, shape = MaterialTheme.shapes.small) {
        Text(
            statusLabel(status),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/** What the user calls the item: its own name, else brand and model, else the category. */
@Composable
internal fun itemTitle(item: GearItem): String =
    item.name
        ?: modelTitle(item)

/** Brand and model. If both are unknown, the name or else the category. */
@Composable
internal fun modelTitle(item: GearItem): String =
    listOfNotNull(item.brand, item.model).joinToString(" ").ifEmpty { null } ?: item.name
        ?: categoryLabel(item.category)
