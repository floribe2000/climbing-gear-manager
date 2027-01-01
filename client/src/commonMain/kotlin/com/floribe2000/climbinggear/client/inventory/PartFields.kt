package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.ChoiceField
import com.floribe2000.climbinggear.client.core.ui.DateField
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.MoveButtons
import com.floribe2000.climbinggear.client.inventory.api.categoryLabel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.ic_delete
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.resources.inventory_error_tag_length
import com.floribe2000.climbinggear.client.resources.inventory_first_use_date
import com.floribe2000.climbinggear.client.resources.inventory_manufacture_date
import com.floribe2000.climbinggear.client.resources.inventory_material
import com.floribe2000.climbinggear.client.resources.inventory_notes
import com.floribe2000.climbinggear.client.resources.inventory_part_add
import com.floribe2000.climbinggear.client.resources.inventory_part_name
import com.floribe2000.climbinggear.client.resources.inventory_part_name_hint
import com.floribe2000.climbinggear.client.resources.inventory_part_number
import com.floribe2000.climbinggear.client.resources.inventory_part_remove
import com.floribe2000.climbinggear.client.resources.inventory_part_serial
import com.floribe2000.climbinggear.client.resources.inventory_part_tag
import com.floribe2000.climbinggear.client.resources.inventory_part_tag_hint
import com.floribe2000.climbinggear.client.resources.inventory_parts_hint
import com.floribe2000.climbinggear.client.resources.inventory_parts_title
import com.floribe2000.climbinggear.client.resources.inventory_split_action
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicate
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What belongs to the item but ages on its own. */
@Composable
internal fun PartFields(
    state: ItemEditorState,
    onChange: FormChange,
) {
    val parts = state.form.parts
    var splitting by rememberSaveable { mutableStateOf(false) }
    Text(
        stringResource(Res.string.inventory_parts_title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
    Text(stringResource(Res.string.inventory_parts_hint), style = MaterialTheme.typography.bodyMedium)
    parts.forEachIndexed { index, part ->
        // Otherwise the fields would keep the cursor and open menus of the part that was there before.
        key(part.id) {
            PartCard(
                state,
                index,
                onChange = { change -> onChange { it.withChangedPart(part.id, change) } },
                onMove = { distance -> onChange { it.withMovedPart(part.id, distance) } },
                onRemove = { onChange { form -> form.copy(parts = form.parts.filter { it.id != part.id }) } },
            )
        }
    }
    if (parts.size < GearItemRules.MAX_PARTS) {
        OutlinedButton(onClick = { onChange { it.withNewPart() } }) {
            Text(stringResource(Res.string.inventory_part_add))
        }
        if (state.form.isLimited(state.material)) {
            TextButton(onClick = { splitting = true }) { Text(stringResource(Res.string.inventory_split_action)) }
        }
    }
    if (splitting) {
        EntryAsPartDialog(
            state.materials.orEmpty(),
            state.latestDate,
            onConfirm = { split -> onChange(split::applyTo) },
            onDismiss = { splitting = false },
        )
    }
}

@Composable
private fun PartCard(
    state: ItemEditorState,
    index: Int,
    onChange: ((PartForm) -> PartForm) -> Unit,
    onMove: (distance: Int) -> Unit,
    onRemove: () -> Unit,
) {
    val parts = state.form.parts
    val part = parts[index]
    val errors = state.partErrors[part.id].orEmpty()
    val title = part.name.ifBlank { stringResource(Res.string.inventory_part_number, index + 1) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (parts.size > 1) {
                    MoveButtons(title, canMoveUp = index > 0, canMoveDown = index < parts.lastIndex, onMove)
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        painterResource(Res.drawable.ic_delete),
                        stringResource(Res.string.inventory_part_remove, title),
                    )
                }
            }
            PartIdentityFields(
                name = part.name,
                category = part.category,
                errors = errors,
                onNameChange = { value -> onChange { it.copy(name = value) } },
                onCategoryChange = { value -> onChange { it.copy(category = value) } },
            )
            MaterialField(
                value = state.materialOf(part.materialId),
                materials = state.materials.orEmpty(),
                isMissing = PartFormError.MATERIAL_MISSING in errors,
                onValueChange = { value -> onChange { it.copy(materialId = value.id) } },
            )
            // Every piece has its own ones, so there is no place for them while several items are created.
            if (!state.form.isForSeveralItems) {
                PartMarkFields(
                    tagId = part.tagId,
                    serial = part.manufacturerSerial,
                    isTagTooLong = PartFormError.TAG_TOO_LONG in errors,
                    isDuplicate = part.id in state.partsWithDuplicateTag,
                    onTagChange = { value -> onChange { it.copy(tagId = value) } },
                    onSerialChange = { value -> onChange { it.copy(manufacturerSerial = value) } },
                )
            }
            DateField(
                label = stringResource(Res.string.inventory_manufacture_date),
                value = part.manufactureDate,
                latest = state.latestDate,
                onValueChange = { value -> onChange { it.copy(manufactureDate = value) } },
                onClear = { onChange { it.copy(manufactureDate = null) } },
            )
            DateField(
                label = stringResource(Res.string.inventory_first_use_date),
                value = part.firstUseDate,
                latest = state.latestDate,
                onValueChange = { value -> onChange { it.copy(firstUseDate = value) } },
                onClear = { onChange { it.copy(firstUseDate = null) } },
            )
            LifetimeField(
                value = part.lifetimeDays,
                material = state.materialOf(part.materialId),
                isInvalid = PartFormError.LIFETIME_INVALID in errors,
                onValueChange = { value -> onChange { it.copy(lifetimeDays = value) } },
            )
            PartNotesField(part.notes) { value -> onChange { it.copy(notes = value) } }
        }
    }
}

@Composable
internal fun PartIdentityFields(
    name: String,
    category: Category?,
    errors: Set<PartFormError>,
    onNameChange: (String) -> Unit,
    onCategoryChange: (Category) -> Unit,
) {
    val required = stringResource(Res.string.inventory_error_required)
    FormTextField(
        label = stringResource(Res.string.inventory_part_name),
        value = name,
        onValueChange = onNameChange,
        maxLength = GearItemRules.MAX_SHORT_TEXT_LENGTH,
        error = required.takeIf { PartFormError.NAME_MISSING in errors },
        hint = stringResource(Res.string.inventory_part_name_hint),
    )
    ChoiceField(
        label = stringResource(Res.string.inventory_category),
        value = category,
        options = Category.selectable,
        optionLabel = { categoryLabel(it) },
        onValueChange = onCategoryChange,
        error = required.takeIf { PartFormError.CATEGORY_MISSING in errors },
    )
}

/** What is printed on a part. Most parts have neither of it. */
@Composable
internal fun PartMarkFields(
    tagId: String,
    serial: String,
    isTagTooLong: Boolean,
    onTagChange: (String) -> Unit,
    onSerialChange: (String) -> Unit,
    isDuplicate: Boolean = false,
) {
    FormTextField(
        label = stringResource(Res.string.inventory_part_tag),
        value = tagId,
        onValueChange = onTagChange,
        maxLength = GearItemRules.MAX_TAG_ID_LENGTH,
        error = stringResource(Res.string.inventory_error_tag_length).takeIf { isTagTooLong },
        hint =
            stringResource(
                if (isDuplicate) Res.string.inventory_tag_duplicate else Res.string.inventory_part_tag_hint,
            ),
    )
    FormTextField(
        label = stringResource(Res.string.inventory_part_serial),
        value = serial,
        onValueChange = onSerialChange,
        maxLength = GearItemRules.MAX_SHORT_TEXT_LENGTH,
    )
}

@Composable
internal fun MaterialField(
    value: Material?,
    materials: List<Material>,
    isMissing: Boolean,
    onValueChange: (Material) -> Unit,
) = ChoiceField(
    label = stringResource(Res.string.inventory_material),
    value = value,
    options = materials,
    optionLabel = { it.name },
    onValueChange = onValueChange,
    error = stringResource(Res.string.inventory_error_required).takeIf { isMissing },
)

@Composable
internal fun PartNotesField(
    value: String,
    onValueChange: (String) -> Unit,
) = FormTextField(
    label = stringResource(Res.string.inventory_notes),
    value = value,
    onValueChange = onValueChange,
    maxLength = GearItemRules.MAX_PART_NOTES_LENGTH,
    singleLine = false,
)
