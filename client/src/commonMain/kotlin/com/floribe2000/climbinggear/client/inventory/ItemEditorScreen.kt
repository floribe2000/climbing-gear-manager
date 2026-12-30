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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.BackInterceptor
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.inventory_discard_action
import com.floribe2000.climbinggear.client.resources.inventory_discard_explanation
import com.floribe2000.climbinggear.client.resources.inventory_discard_title
import com.floribe2000.climbinggear.client.resources.inventory_editor_add_title
import com.floribe2000.climbinggear.client.resources.inventory_editor_edit_title
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.client.resources.inventory_not_found
import com.floribe2000.climbinggear.client.resources.inventory_notes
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
            Column(Modifier.fillMaxSize().imePadding()) {
                // Stays visible, because the marked fields may be outside of the visible part.
                if (state.errors.isNotEmpty()) EditorProblem(stringResource(Res.string.inventory_errors))
                if (state.isDeleted) EditorProblem(stringResource(Res.string.inventory_not_found))
                EditorFields(state, isNew = route.id == null, onChange = viewModel::change, onSave = save)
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

/** Is also read out by a screen reader when it appears. */
@Composable
private fun EditorProblem(text: String) =
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        modifier =
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )

@Composable
private fun EditorFields(
    state: ItemEditorState,
    isNew: Boolean,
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
        IdentityFields(state, isNew, onChange)
        DescriptionFields(state, onChange)
        ConditionFields(state, onChange)
        DateFields(state, onChange)
        RuleFields(state, onChange)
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
