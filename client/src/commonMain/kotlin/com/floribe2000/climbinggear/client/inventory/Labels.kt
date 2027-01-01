package com.floribe2000.climbinggear.client.inventory

import androidx.compose.runtime.Composable
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_decimal_separator
import com.floribe2000.climbinggear.client.resources.inventory_attribute_gate_type
import com.floribe2000.climbinggear.client.resources.inventory_attribute_rope_diameter
import com.floribe2000.climbinggear.client.resources.inventory_attribute_rope_length
import com.floribe2000.climbinggear.client.resources.inventory_attribute_sling_length
import com.floribe2000.climbinggear.client.resources.inventory_gate_ball_lock
import com.floribe2000.climbinggear.client.resources.inventory_gate_screw
import com.floribe2000.climbinggear.client.resources.inventory_gate_solid
import com.floribe2000.climbinggear.client.resources.inventory_gate_triple_lock
import com.floribe2000.climbinggear.client.resources.inventory_gate_twist_lock
import com.floribe2000.climbinggear.client.resources.inventory_gate_wire
import com.floribe2000.climbinggear.client.resources.inventory_unknown_material
import com.floribe2000.climbinggear.contract.gearconfig.Material
import org.jetbrains.compose.resources.stringResource

/** @param material null if this device does not know it, for example before the first synchronisation */
@Composable
internal fun materialLabel(material: Material?): String =
    material?.name ?: stringResource(Res.string.inventory_unknown_material)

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
        "BALL_LOCK" -> stringResource(Res.string.inventory_gate_ball_lock)
        else -> decimalLabel(value)
    }

/** Numbers are stored with a point in every language. */
@Composable
private fun decimalLabel(value: String): String =
    if (value.toDoubleOrNull() == null) value else value.replace(".", stringResource(Res.string.core_decimal_separator))
