package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.BackInterceptor
import com.floribe2000.climbinggear.client.core.ui.ChoiceField
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.DateField
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.inventory_brand
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_condition
import com.floribe2000.climbinggear.client.resources.inventory_discard_action
import com.floribe2000.climbinggear.client.resources.inventory_discard_explanation
import com.floribe2000.climbinggear.client.resources.inventory_discard_title
import com.floribe2000.climbinggear.client.resources.inventory_editor_add_title
import com.floribe2000.climbinggear.client.resources.inventory_editor_edit_title
import com.floribe2000.climbinggear.client.resources.inventory_error_invalid
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.resources.inventory_first_use_date
import com.floribe2000.climbinggear.client.resources.inventory_manufacture_date
import com.floribe2000.climbinggear.client.resources.inventory_material
import com.floribe2000.climbinggear.client.resources.inventory_materials_missing
import com.floribe2000.climbinggear.client.resources.inventory_model
import com.floribe2000.climbinggear.client.resources.inventory_name
import com.floribe2000.climbinggear.client.resources.inventory_not_found
import com.floribe2000.climbinggear.client.resources.inventory_notes
import com.floribe2000.climbinggear.client.resources.inventory_purchase_date
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicate
import com.floribe2000.climbinggear.client.resources.inventory_tag_hint
import com.floribe2000.climbinggear.client.resources.inventory_tag_id
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onSaved called with the id of the item */
@Composable
internal fun ItemEditorScreen(
    route: ItemEditorRoute,
    onClose: () -> Unit,
    onSaved: (id: String) -> Unit,
) {
    val viewModel = koinViewModel<ItemEditorViewModel> { parametersOf(route) }
    val state = viewModel.state
    var discarding by rememberSaveable { mutableStateOf(false) }
    val save = { viewModel.save(onSaved) }
    val close = { if (state?.isChanged == true) discarding = true else onClose() }
    BackInterceptor(enabled = state?.isChanged == true) { discarding = true }
    Screen(
        title =
            stringResource(
                if (route.id == null) Res.string.inventory_editor_add_title else Res.string.inventory_editor_edit_title,
            ),
        onBack = close,
        actions = {
            TextButton(onClick = save, enabled = state?.canSave == true) { Text(stringResource(Res.string.core_save)) }
        },
    ) {
        if (state != null) {
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IdentityFields(state, viewModel::change)
                DateFields(state, viewModel::change)
                if (state.isDeleted) {
                    Text(stringResource(Res.string.inventory_not_found), color = MaterialTheme.colorScheme.error)
                }
                Button(onClick = save, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.core_save))
                }
            }
        }
    }
    if (discarding) {
        ConfirmDialog(
            title = stringResource(Res.string.inventory_discard_title),
            text = stringResource(Res.string.inventory_discard_explanation),
            confirmLabel = stringResource(Res.string.inventory_discard_action),
            onConfirm = onClose,
            onDismiss = { discarding = false },
        )
    }
}

@Composable
private fun IdentityFields(
    state: ItemEditorState,
    onChange: ((ItemForm) -> ItemForm) -> Unit,
) {
    val form = state.form
    val required = stringResource(Res.string.inventory_error_required)
    FormTextField(
        label = stringResource(Res.string.inventory_tag_id),
        value = form.tagId,
        onValueChange = { text -> onChange { it.copy(tagId = text) } },
        maxLength = GearItemRules.MAX_TAG_ID_LENGTH,
        error =
            when {
                ItemFormError.TAG_MISSING in state.errors -> required
                ItemFormError.TAG_INVALID in state.errors -> stringResource(Res.string.inventory_error_invalid)
                else -> null
            },
        hint =
            stringResource(
                if (state.hasDuplicateTag) Res.string.inventory_tag_duplicate else Res.string.inventory_tag_hint,
            ),
    )
    ChoiceField(
        label = stringResource(Res.string.inventory_category),
        value = form.category,
        options = Category.selectable,
        optionLabel = { categoryLabel(it) },
        onValueChange = { category -> onChange { it.copy(category = category) } },
        error = required.takeIf { ItemFormError.CATEGORY_MISSING in state.errors },
    )
    val materials = state.materials.orEmpty()
    ChoiceField(
        label = stringResource(Res.string.inventory_material),
        value = materials.find { it.id == form.materialId },
        options = materials,
        optionLabel = { it.name },
        onValueChange = { material -> onChange { it.copy(materialId = material.id) } },
        error = required.takeIf { ItemFormError.MATERIAL_MISSING in state.errors },
    )
    if (state.materials?.isEmpty() == true) Text(stringResource(Res.string.inventory_materials_missing))
    ShortTextField(
        stringResource(Res.string.inventory_brand),
        form.brand,
    ) { text -> onChange { it.copy(brand = text) } }
    ShortTextField(
        stringResource(Res.string.inventory_model),
        form.model,
    ) { text -> onChange { it.copy(model = text) } }
    ShortTextField(stringResource(Res.string.inventory_name), form.name) { text -> onChange { it.copy(name = text) } }
    ChoiceField(
        label = stringResource(Res.string.inventory_condition),
        value = form.condition,
        options = Condition.selectable,
        optionLabel = { conditionLabel(it) },
        onValueChange = { condition -> onChange { it.copy(condition = condition) } },
    )
}

@Composable
private fun DateFields(
    state: ItemEditorState,
    onChange: ((ItemForm) -> ItemForm) -> Unit,
) {
    val form = state.form
    DateField(
        label = stringResource(Res.string.inventory_manufacture_date),
        value = form.manufactureDate,
        latest = state.latestDate,
        onValueChange = { date -> onChange { it.copy(manufactureDate = date) } },
        onClear = { onChange { it.copy(manufactureDate = null) } },
    )
    DateField(
        label = stringResource(Res.string.inventory_purchase_date),
        value = form.purchaseDate,
        latest = state.latestDate,
        onValueChange = { date -> onChange { it.copy(purchaseDate = date) } },
        onClear = { onChange { it.copy(purchaseDate = null) } },
    )
    DateField(
        label = stringResource(Res.string.inventory_first_use_date),
        value = form.firstUseDate,
        latest = state.latestDate,
        onValueChange = { date -> onChange { it.copy(firstUseDate = date) } },
        onClear = { onChange { it.copy(firstUseDate = null) } },
    )
    FormTextField(
        label = stringResource(Res.string.inventory_notes),
        value = form.notes,
        onValueChange = { text -> onChange { it.copy(notes = text) } },
        maxLength = GearItemRules.MAX_NOTES_LENGTH,
        singleLine = false,
    )
}

@Composable
private fun ShortTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) = FormTextField(label, value, onValueChange, maxLength = GearItemRules.MAX_SHORT_TEXT_LENGTH)
