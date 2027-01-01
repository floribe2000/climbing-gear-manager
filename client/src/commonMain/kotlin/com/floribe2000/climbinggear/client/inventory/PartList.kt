package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.StatusChip
import com.floribe2000.climbinggear.client.inventory.api.categoryLabel
import com.floribe2000.climbinggear.client.inventory.api.dateLabel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_first_use_date
import com.floribe2000.climbinggear.client.resources.inventory_lifetime
import com.floribe2000.climbinggear.client.resources.inventory_manufacture_date
import com.floribe2000.climbinggear.client.resources.inventory_material
import com.floribe2000.climbinggear.client.resources.inventory_notes
import com.floribe2000.climbinggear.client.resources.inventory_part_replace
import com.floribe2000.climbinggear.client.resources.inventory_part_separate
import com.floribe2000.climbinggear.client.resources.inventory_parts_title
import com.floribe2000.climbinggear.client.resources.inventory_replace_by
import com.floribe2000.climbinggear.client.resources.inventory_serial
import com.floribe2000.climbinggear.client.resources.inventory_tag_id
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.contract.inventory.ItemComponent
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of an item, each with the day on which it has to be replaced. Shows nothing if there are none.
 *
 * @param onSeparate makes the part an item of its own
 */
@Composable
internal fun PartList(
    row: ItemWithStatus,
    today: LocalDate,
    canEdit: Boolean,
    onReplace: (partId: String, replacement: Replacement) -> Unit,
    onSeparate: (partId: String) -> Unit,
) {
    var replacing by rememberSaveable { mutableStateOf<String?>(null) }
    val parts = row.components.mapNotNull { component -> component.part?.let { it to component } }
    if (parts.isEmpty()) return
    // The server refuses a changed list with a category that this app version does not know.
    val canChange = canEdit && parts.none { (part) -> part.category == Category.UNKNOWN }
    HorizontalDivider()
    Text(
        stringResource(Res.string.inventory_parts_title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
    parts.forEach { (part, component) ->
        // Nothing is missing any more once the item is retired.
        PartDetails(part, component, isMissingData = row.isMissingData && component.isMissingData)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PartButton(Res.string.inventory_part_replace, part, canChange) { replacing = part.id }
            PartButton(Res.string.inventory_part_separate, part, canChange) { onSeparate(part.id) }
        }
    }
    parts.find { (part) -> part.id == replacing }?.let { (part) ->
        ReplacePartDialog(
            part,
            today,
            canConfirm = canChange,
            onConfirm = { onReplace(part.id, it) },
            onDismiss = { replacing = null },
        )
    }
}

@Composable
private fun PartButton(
    label: StringResource,
    part: GearPart,
    isEnabled: Boolean,
    onClick: () -> Unit,
) {
    val action = stringResource(label)
    OutlinedButton(
        onClick = onClick,
        enabled = isEnabled,
        // Otherwise a screen reader could not tell the buttons of the parts apart.
        modifier = Modifier.semantics { contentDescription = "$action: ${part.name}" },
    ) {
        Text(action)
    }
}

@Composable
private fun PartDetails(
    part: GearPart,
    component: ItemComponent,
    isMissingData: Boolean,
) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            part.name,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (isMissingData) StatusChip(DerivedStatus.MISSING_DATA)
    }
    Fact(
        stringResource(Res.string.inventory_replace_by),
        component.retireBy?.let { dateLabel(it, isCertain = !isMissingData) },
    )
    Fact(stringResource(Res.string.inventory_tag_id), part.tagId)
    Fact(stringResource(Res.string.inventory_serial), part.manufacturerSerial)
    Fact(stringResource(Res.string.inventory_category), categoryLabel(part.category))
    Fact(stringResource(Res.string.inventory_material), materialLabel(component.material))
    Fact(stringResource(Res.string.inventory_manufacture_date), part.manufactureDate?.let(::formatDate))
    Fact(stringResource(Res.string.inventory_first_use_date), part.firstUseDate?.let(::formatDate))
    Fact(stringResource(Res.string.inventory_lifetime), part.maxLifetimeFromManufactureDaysOverride?.toString())
    Fact(stringResource(Res.string.inventory_notes), part.notes)
}
