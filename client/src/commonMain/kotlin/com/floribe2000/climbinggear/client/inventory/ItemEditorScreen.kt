package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.EditorScreen
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.inventory_editor_add_title
import com.floribe2000.climbinggear.client.resources.inventory_editor_edit_title
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.client.resources.inventory_not_found
import com.floribe2000.climbinggear.client.resources.inventory_notes
import com.floribe2000.climbinggear.client.resources.inventory_part_separate
import com.floribe2000.climbinggear.client.resources.inventory_part_separate_hint
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onSaved called with the ids of the items */
@Composable
internal fun ItemEditorScreen(
    route: ItemEditorRoute,
    onClose: () -> Unit,
    onSaved: (ids: List<String>) -> Unit,
) {
    val viewModel = koinViewModel<ItemEditorViewModel> { parametersOf(route) }
    val state = viewModel.state
    val save = { viewModel.save(onSaved) }
    EditorScreen(
        title =
            stringResource(
                when {
                    route.id != null -> Res.string.inventory_editor_edit_title
                    route.partId != null -> Res.string.inventory_part_separate
                    else -> Res.string.inventory_editor_add_title
                },
            ),
        isChanged = state?.isChanged == true,
        canSave = state?.canSave == true,
        problems =
            listOfNotNull(
                stringResource(Res.string.inventory_errors).takeIf { !state?.errors.isNullOrEmpty() },
                stringResource(Res.string.inventory_not_found).takeIf { state?.isDeleted == true },
            ),
        onSave = save,
        onClose = onClose,
        missing = stringResource(Res.string.inventory_not_found).takeIf { viewModel.isMissing },
        content = state?.let { { EditorFields(it, route, viewModel::change, save) } },
    )
}

@Composable
private fun EditorFields(
    state: ItemEditorState,
    route: ItemEditorRoute,
    onChange: ((ItemForm) -> ItemForm) -> Unit,
    onSave: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OwnerNote(state.owner)
        if (route.partId != null) Text(stringResource(Res.string.inventory_part_separate_hint))
        IdentityFields(state, canCreateSeveral = route.id == null && route.partId == null, onChange)
        DescriptionFields(state, onChange)
        ConditionFields(state, onChange)
        DateFields(state, onChange)
        RuleFields(state, onChange)
        PartFields(state, onChange)
        FormTextField(
            label = stringResource(Res.string.inventory_notes),
            value = state.form.notes,
            onValueChange = { text -> onChange { it.copy(notes = text) } },
            maxLength = GearItemRules.MAX_NOTES_LENGTH,
            singleLine = false,
        )
        Button(onClick = onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.core_save))
        }
    }
}
