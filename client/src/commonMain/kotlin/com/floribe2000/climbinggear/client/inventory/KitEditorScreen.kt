package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.EditorScreen
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.inventory.api.ItemRow
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.KitEditorRoute
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_empty
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.client.resources.inventory_kit_description
import com.floribe2000.climbinggear.client.resources.inventory_kit_editor_add_title
import com.floribe2000.climbinggear.client.resources.inventory_kit_editor_edit_title
import com.floribe2000.climbinggear.client.resources.inventory_kit_item_count
import com.floribe2000.climbinggear.client.resources.inventory_kit_items_hint
import com.floribe2000.climbinggear.client.resources.inventory_kit_name
import com.floribe2000.climbinggear.client.resources.inventory_kit_not_found
import com.floribe2000.climbinggear.client.resources.inventory_kit_select_shown
import com.floribe2000.climbinggear.client.resources.inventory_kit_too_many_items
import com.floribe2000.climbinggear.client.resources.inventory_no_match
import com.floribe2000.climbinggear.contract.inventory.KitRules
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun KitEditorScreen(
    route: KitEditorRoute,
    onClose: () -> Unit,
) {
    val viewModel = koinViewModel<KitEditorViewModel> { parametersOf(route) }
    val state = viewModel.state
    EditorScreen(
        title =
            stringResource(
                if (route.id == null) {
                    Res.string.inventory_kit_editor_add_title
                } else {
                    Res.string.inventory_kit_editor_edit_title
                },
            ),
        isChanged = state?.isChanged == true,
        canSave = state?.canSave == true,
        problems = state?.let { problems(it) }.orEmpty(),
        onSave = { viewModel.save(onSaved = onClose) },
        onClose = onClose,
        missing = stringResource(Res.string.inventory_kit_not_found).takeIf { viewModel.isMissing },
        content = state?.let { { KitFields(it, viewModel::change, viewModel::search) } },
    )
}

@Composable
private fun problems(state: KitEditorState): List<String> =
    listOfNotNull(
        stringResource(Res.string.inventory_errors).takeIf { state.showErrors && state.form.isNameMissing },
        stringResource(Res.string.inventory_kit_too_many_items, KitRules.MAX_ITEMS)
            .takeIf { state.form.hasTooManyItems },
        stringResource(Res.string.inventory_kit_not_found).takeIf { state.isDeleted },
    )

@Composable
private fun KitFields(
    state: KitEditorState,
    onChange: ((KitForm) -> KitForm) -> Unit,
    onSearch: (String) -> Unit,
) {
    val items = state.items
    // Compared for every row, and a kit can have many items.
    val selected = remember(state.form.itemIds) { state.form.itemIds.toSet() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "fields") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OwnerNote(state.owner)
                FormTextField(
                    label = stringResource(Res.string.inventory_kit_name),
                    value = state.form.name,
                    onValueChange = { text -> onChange { it.copy(name = text) } },
                    maxLength = KitRules.MAX_NAME_LENGTH,
                    error =
                        stringResource(Res.string.inventory_error_required)
                            .takeIf { state.showErrors && state.form.isNameMissing },
                )
                FormTextField(
                    label = stringResource(Res.string.inventory_kit_description),
                    value = state.form.description,
                    onValueChange = { text -> onChange { it.copy(description = text) } },
                    maxLength = KitRules.MAX_DESCRIPTION_LENGTH,
                    singleLine = false,
                )
                Text(
                    if (state.selectedCount == 0) {
                        stringResource(Res.string.inventory_kit_items_hint)
                    } else {
                        stringResource(Res.string.inventory_kit_item_count, state.selectedCount)
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                SearchField(state.query, onSearch)
                TextButton(
                    onClick = { onChange { form -> form.addAll(items.orEmpty().map { it.item.id }) } },
                    enabled = items.orEmpty().any { it.item.id !in selected },
                ) {
                    Text(stringResource(Res.string.inventory_kit_select_shown))
                }
            }
        }
        when {
            items == null -> {
                item { Loading() }
            }

            items.isEmpty() -> {
                item {
                    Message(
                        stringResource(
                            if (state.query.isBlank()) Res.string.inventory_empty else Res.string.inventory_no_match,
                        ),
                    )
                }
            }

            else -> {
                items(items, key = { it.item.id }) { row ->
                    SelectableItem(row, row.item.id in selected) { onChange { it.toggle(row.item.id) } }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun SelectableItem(
    row: ItemWithStatus,
    isSelected: Boolean,
    onToggle: () -> Unit,
) = ItemRow(
    row,
    Modifier.toggleable(isSelected, role = Role.Checkbox, onValueChange = { onToggle() }),
    leadingContent = { Checkbox(isSelected, onCheckedChange = null) },
)
