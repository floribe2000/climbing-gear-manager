package com.floribe2000.climbinggear.client.inspections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.EditorScreen
import com.floribe2000.climbinggear.client.core.ui.FilterChoice
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.inspections.api.StartSessionRoute
import com.floribe2000.climbinggear.client.inventory.api.SearchField
import com.floribe2000.climbinggear.client.inventory.api.SelectableItem
import com.floribe2000.climbinggear.client.inventory.api.categoryLabel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inspections_check_notes
import com.floribe2000.climbinggear.client.resources.inspections_session_due_only
import com.floribe2000.climbinggear.client.resources.inspections_session_item_count
import com.floribe2000.climbinggear.client.resources.inspections_session_items_hint
import com.floribe2000.climbinggear.client.resources.inspections_session_items_missing
import com.floribe2000.climbinggear.client.resources.inspections_session_nothing_to_check
import com.floribe2000.climbinggear.client.resources.inspections_session_select_none
import com.floribe2000.climbinggear.client.resources.inspections_session_start
import com.floribe2000.climbinggear.client.resources.inspections_session_start_action
import com.floribe2000.climbinggear.client.resources.inspections_session_suggested_title
import com.floribe2000.climbinggear.client.resources.inspections_session_title
import com.floribe2000.climbinggear.client.resources.inspections_session_title_missing
import com.floribe2000.climbinggear.client.resources.inspections_session_too_many_items
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_kit
import com.floribe2000.climbinggear.client.resources.inventory_kit_select_shown
import com.floribe2000.climbinggear.client.resources.inventory_no_match
import com.floribe2000.climbinggear.contract.inspections.SessionRules
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Names a new session and chooses its items. */
@Composable
internal fun StartSessionScreen(
    route: StartSessionRoute,
    onClose: () -> Unit,
    onStarted: (sessionId: String) -> Unit,
) {
    val viewModel = koinViewModel<StartSessionViewModel> { parametersOf(route) }
    val state = viewModel.state
    val suggestedTitle = stringResource(Res.string.inspections_session_suggested_title, formatDate(state.today))
    EditorScreen(
        title = stringResource(Res.string.inspections_session_start),
        isChanged = state.isChanged,
        canSave = state.canStart,
        problems = if (state.showErrors) problems(state.form) else emptyList(),
        onSave = { viewModel.start(suggestedTitle, onStarted) },
        onClose = onClose,
        saveLabel = stringResource(Res.string.inspections_session_start_action),
    ) {
        SessionFields(state, suggestedTitle, viewModel::change, viewModel::changeFilter)
    }
}

@Composable
private fun problems(form: SessionForm): List<String> =
    listOfNotNull(
        stringResource(Res.string.inspections_session_title_missing).takeIf { form.isTitleMissing },
        stringResource(Res.string.inspections_session_items_missing).takeIf { form.itemIds.isEmpty() },
        stringResource(Res.string.inspections_session_too_many_items, SessionRules.MAX_ITEMS)
            .takeIf { form.hasTooManyItems },
    )

@Composable
private fun SessionFields(
    state: StartSessionState,
    suggestedTitle: String,
    onChange: ((SessionForm) -> SessionForm) -> Unit,
    onChangeFilter: ((SessionFilter) -> SessionFilter) -> Unit,
) {
    val form = state.form
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "fields") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OwnerNote(state.owner)
                FormTextField(
                    label = stringResource(Res.string.inspections_session_title),
                    value = form.title ?: suggestedTitle,
                    onValueChange = { text -> onChange { it.copy(title = text) } },
                    maxLength = SessionRules.MAX_TITLE_LENGTH,
                )
                FormTextField(
                    label = stringResource(Res.string.inspections_check_notes),
                    value = form.notes,
                    onValueChange = { text -> onChange { it.copy(notes = text) } },
                    maxLength = GearItemRules.MAX_NOTES_LENGTH,
                    singleLine = false,
                )
                Text(
                    if (form.itemIds.isEmpty()) {
                        stringResource(Res.string.inspections_session_items_hint)
                    } else {
                        stringResource(Res.string.inspections_session_item_count, form.itemIds.size)
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Filters(state, onChangeFilter)
                Selection(state, onChange)
            }
        }
        when {
            state.candidates == null -> {
                item { Loading() }
            }

            state.shown.isEmpty() -> {
                item {
                    Message(
                        stringResource(
                            if (state.candidates.isEmpty()) {
                                Res.string.inspections_session_nothing_to_check
                            } else {
                                Res.string.inventory_no_match
                            },
                        ),
                    )
                }
            }

            else -> {
                items(state.shown, key = { it.item.id }) { row ->
                    SelectableItem(row, row.item.id in form.itemIds) { onChange { it.toggle(row.item.id) } }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun Filters(
    state: StartSessionState,
    onChange: ((SessionFilter) -> SessionFilter) -> Unit,
) {
    val filter = state.filter
    SearchField(filter.query) { text -> onChange { it.copy(query = text) } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = filter.isDueOnly,
            onClick = { onChange { it.copy(isDueOnly = !it.isDueOnly) } },
            label = { Text(stringResource(Res.string.inspections_session_due_only)) },
        )
        FilterChoice(
            label = stringResource(Res.string.inventory_category),
            value = filter.category,
            options =
                state.candidates
                    .orEmpty()
                    .map { it.item.category }
                    .distinct()
                    .sorted(),
            optionLabel = { categoryLabel(it) },
            onValueChange = { category -> onChange { it.copy(category = category) } },
        )
        if (state.kits.isNotEmpty()) {
            FilterChoice(
                label = stringResource(Res.string.inventory_kit),
                value = state.kits.find { it.id == filter.kitId },
                options = state.kits,
                optionLabel = { it.name },
                onValueChange = { kit -> onChange { it.copy(kitId = kit?.id) } },
            )
        }
    }
}

@Composable
private fun Selection(
    state: StartSessionState,
    onChange: ((SessionForm) -> SessionForm) -> Unit,
) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    TextButton(
        onClick = { onChange { form -> form.copy(itemIds = form.itemIds + state.shown.map { it.item.id }) } },
        enabled = state.shown.any { it.item.id !in state.form.itemIds },
    ) {
        Text(stringResource(Res.string.inventory_kit_select_shown))
    }
    TextButton(
        onClick = { onChange { it.copy(itemIds = emptySet()) } },
        enabled = state.form.itemIds.isNotEmpty(),
    ) {
        Text(stringResource(Res.string.inspections_session_select_none))
    }
}
