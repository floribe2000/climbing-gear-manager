package com.floribe2000.climbinggear.client.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.clubs.api.InventorySwitcher
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.RefreshableList
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.inventory.api.ItemRow
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.statusColor
import com.floribe2000.climbinggear.client.inventory.api.statusLabel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.app_name
import com.floribe2000.climbinggear.client.resources.dashboard_add
import com.floribe2000.climbinggear.client.resources.dashboard_all_fine
import com.floribe2000.climbinggear.client.resources.dashboard_empty
import com.floribe2000.climbinggear.client.resources.dashboard_incomplete
import com.floribe2000.climbinggear.client.resources.dashboard_next_check
import com.floribe2000.climbinggear.client.resources.dashboard_none_in_use
import com.floribe2000.climbinggear.client.resources.dashboard_show_all
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** So many items of a section are shown before the user asks for the rest. */
private const val PREVIEW_SIZE = 5

@Composable
internal fun DashboardScreen(
    selectedId: String?,
    initialStatus: DerivedStatus?,
    onOpenItem: (id: String) -> Unit,
    onAddItem: (clubId: String?) -> Unit,
    actions: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<DashboardViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val owner by viewModel.owner.collectAsStateWithLifecycle()
    // Another inventory starts from the top and with everything that is urgent.
    val list = key(owner) { rememberLazyListState() }
    var selected by rememberSaveable { mutableStateOf(initialStatus) }
    var ownerOfSelection by rememberSaveable { mutableStateOf(owner.id) }
    if (ownerOfSelection != owner.id) {
        ownerOfSelection = owner.id
        selected = null
    }
    val open = state.sections.find { it.status == selected }
    LaunchedEffect(state.isLoading, open) {
        // The last item of the chosen section was checked, for example.
        if (!state.isLoading && open == null) selected = null
    }

    fun select(status: DerivedStatus?) {
        selected = status
        // Otherwise the shorter list could start below its most urgent items.
        list.requestScrollToItem(0)
    }
    val title = stringResource(Res.string.app_name)
    Screen(title, onBack = null, titleContent = { InventorySwitcher(title) }, actions = { actions() }) {
        RefreshableList(state.isLoading, state.sync.isSyncing, viewModel::refresh, list) {
            if (state.isLoading) {
                item { Loading() }
                return@RefreshableList
            }
            item { Summary(state, onAddItem = { onAddItem(owner.clubId) }) }
            if (state.sections.isEmpty()) return@RefreshableList
            item {
                Counts(
                    state.sections,
                    selected = open?.status,
                    onSelect = { status -> select(status.takeIf { it != open?.status }) },
                )
            }
            (open?.let(::listOf) ?: state.sections).forEach { section ->
                section(
                    section,
                    size = if (open == null) PREVIEW_SIZE else section.items.size,
                    onShowAll = { select(section.status) },
                    selectedId = selectedId,
                    onOpenItem = onOpenItem,
                )
            }
        }
    }
}

/** What there is to say apart from the sections. Nothing may sound reassuring as long as gear could be missing. */
@Composable
private fun Summary(
    state: DashboardState,
    onAddItem: () -> Unit,
) = when {
    state.isIncomplete -> Message(stringResource(Res.string.dashboard_incomplete))
    state.items.isNullOrEmpty() -> NoGear(state.canAdd, onAddItem)
    !state.isAnythingInUse -> Message(stringResource(Res.string.dashboard_none_in_use))
    state.sections.isEmpty() -> AllFine(state.nextCheck)
    else -> Unit
}

private fun LazyListScope.section(
    section: DueSection,
    size: Int,
    onShowAll: () -> Unit,
    selectedId: String?,
    onOpenItem: (id: String) -> Unit,
) {
    item(key = section.status) {
        Text(
            statusLabel(section.status),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
        )
    }
    // An item can be in two sections.
    items(section.items.take(size), key = { "${section.status} ${it.item.id}" }) { row ->
        ItemRow(row, Modifier.clickable { onOpenItem(row.item.id) }, isSelected = row.item.id == selectedId)
        HorizontalDivider()
    }
    if (section.items.size > size) {
        item(key = "${section.status} all") {
            TextButton(onClick = onShowAll, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(Res.string.dashboard_show_all, section.items.size))
            }
        }
    }
}

/** How many items need what. Choosing one shows only these items. */
@Composable
private fun Counts(
    sections: List<DueSection>,
    selected: DerivedStatus?,
    onSelect: (DerivedStatus) -> Unit,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sections.forEach { section ->
            val color = statusColor(section.status)
            val isSelected = section.status == selected
            Surface(
                selected = isSelected,
                onClick = { onSelect(section.status) },
                color = color.container,
                contentColor = color.content,
                shape = MaterialTheme.shapes.medium,
                border = if (isSelected) BorderStroke(2.dp, color.content) else null,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(section.items.size.toString(), style = MaterialTheme.typography.headlineMedium)
                    Text(statusLabel(section.status), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun NoGear(
    canAdd: Boolean,
    onAdd: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Message(stringResource(Res.string.dashboard_empty))
        Button(onClick = onAdd, enabled = canAdd) { Text(stringResource(Res.string.dashboard_add)) }
    }
}

@Composable
private fun AllFine(nextCheck: ItemWithStatus?) {
    val fine = stringResource(Res.string.dashboard_all_fine)
    val next =
        nextCheck?.nextCheck?.let {
            stringResource(Res.string.dashboard_next_check, formatDate(it), nextCheck.item.tagId)
        }
    Message(listOfNotNull(fine, next).joinToString("\n\n"))
}
