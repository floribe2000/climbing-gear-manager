package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.inspections.api.ItemInspections
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.StatusChip
import com.floribe2000.climbinggear.client.inventory.api.categoryLabel
import com.floribe2000.climbinggear.client.inventory.api.conditionLabel
import com.floribe2000.climbinggear.client.inventory.api.dateLabel
import com.floribe2000.climbinggear.client.inventory.api.itemTitle
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_delete
import com.floribe2000.climbinggear.client.resources.ic_copy
import com.floribe2000.climbinggear.client.resources.ic_delete
import com.floribe2000.climbinggear.client.resources.ic_edit
import com.floribe2000.climbinggear.client.resources.inventory_brand
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_check_interval
import com.floribe2000.climbinggear.client.resources.inventory_condition
import com.floribe2000.climbinggear.client.resources.inventory_copy
import com.floribe2000.climbinggear.client.resources.inventory_delete_explanation
import com.floribe2000.climbinggear.client.resources.inventory_delete_title
import com.floribe2000.climbinggear.client.resources.inventory_edit
import com.floribe2000.climbinggear.client.resources.inventory_first_use_date
import com.floribe2000.climbinggear.client.resources.inventory_kits_title
import com.floribe2000.climbinggear.client.resources.inventory_lifetime
import com.floribe2000.climbinggear.client.resources.inventory_manufacture_date
import com.floribe2000.climbinggear.client.resources.inventory_material
import com.floribe2000.climbinggear.client.resources.inventory_missing_data
import com.floribe2000.climbinggear.client.resources.inventory_model
import com.floribe2000.climbinggear.client.resources.inventory_next_check
import com.floribe2000.climbinggear.client.resources.inventory_not_found
import com.floribe2000.climbinggear.client.resources.inventory_notes
import com.floribe2000.climbinggear.client.resources.inventory_purchase_date
import com.floribe2000.climbinggear.client.resources.inventory_replace_part
import com.floribe2000.climbinggear.client.resources.inventory_retire_by
import com.floribe2000.climbinggear.client.resources.inventory_retired_at
import com.floribe2000.climbinggear.client.resources.inventory_retired_reason
import com.floribe2000.climbinggear.client.resources.inventory_serial
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicate
import com.floribe2000.climbinggear.contract.inventory.AttributeSchema
import com.floribe2000.climbinggear.contract.inventory.Kit
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Everything about one item, and the place where it is marked as checked.
 *
 * @param onBack null if the details are shown next to a list
 */
@Composable
internal fun ItemDetailScreen(
    itemId: String,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onSeparatePart: (partId: String) -> Unit,
    onCheck: () -> Unit,
    onOpenInspection: (inspectionId: String) -> Unit,
) {
    val viewModel = koinViewModel<ItemDetailViewModel> { parametersOf(itemId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var deleting by rememberSaveable { mutableStateOf(false) }
    val row = state.item
    Screen(
        title = row?.item?.tagId.orEmpty(),
        onBack = onBack,
        actions = {
            if (row != null) {
                IconButton(onClick = onCopy, enabled = state.canEdit) {
                    Icon(painterResource(Res.drawable.ic_copy), stringResource(Res.string.inventory_copy))
                }
                IconButton(onClick = onEdit, enabled = state.canEdit) {
                    Icon(painterResource(Res.drawable.ic_edit), stringResource(Res.string.inventory_edit))
                }
                IconButton(onClick = { deleting = true }, enabled = state.canEdit) {
                    Icon(painterResource(Res.drawable.ic_delete), stringResource(Res.string.inventory_delete_title))
                }
            }
        },
    ) {
        when {
            // Only this can be scrolled. With something shorter in between, the position would be lost.
            row != null -> {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ItemDetails(row, state.kits, state.hasDuplicateTag, onCheck, onOpenInspection)
                    PartList(row, viewModel.latestDate, state.canEdit, viewModel::replacePart, onSeparatePart)
                }
            }

            state.isLoading -> {
                Loading()
            }

            else -> {
                Message(stringResource(Res.string.inventory_not_found))
                // Next to a list there is no way back.
                if (onBack == null) LaunchedEffect(Unit) { onDeleted() }
            }
        }
    }
    if (deleting && row != null) {
        ConfirmDialog(
            title = stringResource(Res.string.inventory_delete_title),
            text = stringResource(Res.string.inventory_delete_explanation, row.item.tagId),
            confirmLabel = stringResource(Res.string.core_delete),
            onConfirm = { viewModel.delete(onDeleted) },
            onDismiss = { deleting = false },
            canConfirm = state.canEdit,
        )
    }
}

@Composable
private fun ItemDetails(
    row: ItemWithStatus,
    kits: List<Kit>,
    hasDuplicateTag: Boolean,
    onCheck: () -> Unit,
    onOpenInspection: (inspectionId: String) -> Unit,
) {
    val item = row.item
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(itemTitle(item), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        StatusChip(row.status)
    }
    OwnerNote(item.owner)
    if (hasDuplicateTag) Warning(stringResource(Res.string.inventory_tag_duplicate))
    if (row.isMissingData) Warning(stringResource(Res.string.inventory_missing_data))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Fact(
            stringResource(Res.string.inventory_next_check),
            row.nextCheck?.let { dateLabel(it, row.isNextCheckCertain) },
        )
        Fact(
            row.partToReplace?.let { stringResource(Res.string.inventory_replace_part, it.name) }
                ?: stringResource(Res.string.inventory_retire_by),
            row.retireBy?.let { dateLabel(it, row.isRetireByCertain) },
        )
        if (row.partToReplace != null) {
            val itself = row.components.first()
            // A new part does not help if the item itself is almost as old.
            Fact(
                stringResource(Res.string.inventory_retire_by),
                itself.retireBy?.let { dateLabel(it, isCertain = !row.isMissingData || !itself.isMissingData) },
            )
        }
        Fact(stringResource(Res.string.inventory_condition), conditionLabel(item.condition))
        Fact(stringResource(Res.string.inventory_retired_at), item.retiredAt?.let(::formatDate))
        Fact(stringResource(Res.string.inventory_retired_reason), item.retiredReason)
    }
    HorizontalDivider()
    ItemInspections(item, onCheck, onOpenInspection)
    HorizontalDivider()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Fact(stringResource(Res.string.inventory_category), categoryLabel(item.category))
        Fact(
            stringResource(Res.string.inventory_material),
            materialLabel(row.components.first().material),
        )
        Fact(stringResource(Res.string.inventory_brand), item.brand)
        Fact(stringResource(Res.string.inventory_model), item.model)
        Fact(stringResource(Res.string.inventory_serial), item.manufacturerSerial)
        AttributeSchema.forCategory(item.category).forEach { (key) ->
            Fact(attributeLabel(key), item.attributes[key]?.let { attributeValueLabel(it) })
        }
        Fact(stringResource(Res.string.inventory_kits_title), kits.joinToString { it.name }.ifEmpty { null })
        Fact(stringResource(Res.string.inventory_manufacture_date), item.manufactureDate?.let(::formatDate))
        Fact(stringResource(Res.string.inventory_purchase_date), item.purchaseDate?.let(::formatDate))
        Fact(stringResource(Res.string.inventory_first_use_date), item.firstUseDate?.let(::formatDate))
        Fact(stringResource(Res.string.inventory_check_interval), item.checkIntervalDaysOverride?.toString())
        Fact(stringResource(Res.string.inventory_lifetime), item.maxLifetimeFromManufactureDaysOverride?.toString())
        Fact(stringResource(Res.string.inventory_notes), item.notes)
    }
}

/** Shows nothing if there is no value. */
@Composable
internal fun Fact(
    label: String,
    value: String?,
) {
    if (value == null) return
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

@Composable
private fun Warning(text: String) = Text(text, color = MaterialTheme.colorScheme.error)
