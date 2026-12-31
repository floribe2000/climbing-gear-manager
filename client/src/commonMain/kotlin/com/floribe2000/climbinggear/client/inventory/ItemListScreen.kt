package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.core.ui.FilterChoice
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.app_name
import com.floribe2000.climbinggear.client.resources.core_clear
import com.floribe2000.climbinggear.client.resources.core_collapse
import com.floribe2000.climbinggear.client.resources.core_expand
import com.floribe2000.climbinggear.client.resources.ic_add
import com.floribe2000.climbinggear.client.resources.ic_close
import com.floribe2000.climbinggear.client.resources.ic_expand
import com.floribe2000.climbinggear.client.resources.ic_search
import com.floribe2000.climbinggear.client.resources.inventory_add
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_empty
import com.floribe2000.climbinggear.client.resources.inventory_group_by_model
import com.floribe2000.climbinggear.client.resources.inventory_group_title
import com.floribe2000.climbinggear.client.resources.inventory_loading
import com.floribe2000.climbinggear.client.resources.inventory_next_check_row
import com.floribe2000.climbinggear.client.resources.inventory_no_match
import com.floribe2000.climbinggear.client.resources.inventory_not_checked
import com.floribe2000.climbinggear.client.resources.inventory_search
import com.floribe2000.climbinggear.client.resources.inventory_sort_by_next_check
import com.floribe2000.climbinggear.client.resources.inventory_status
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import com.floribe2000.climbinggear.contract.inventory.TagIds
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** All items of the user, which is the start screen. */
@Composable
internal fun ItemListScreen(
    onOpenItem: (id: String) -> Unit,
    onAddItem: () -> Unit,
    actions: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<ItemListViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    Screen(
        title = stringResource(Res.string.app_name),
        onBack = null,
        actions = { actions() },
        floatingActionButton = {
            if (state.canAdd) {
                ExtendedFloatingActionButton(
                    onClick = onAddItem,
                    icon = { Icon(painterResource(Res.drawable.ic_add), stringResource(Res.string.inventory_add)) },
                    text = { Text(stringResource(Res.string.inventory_add)) },
                )
            }
        },
    ) {
        ItemList(
            state,
            viewModel.options,
            onChangeOptions = viewModel::change,
            onRefresh = viewModel::refresh,
            onOpenItem = onOpenItem,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemList(
    state: ItemListState,
    options: ItemListOptions,
    onChangeOptions: ((ItemListOptions) -> ItemListOptions) -> Unit,
    onRefresh: () -> Unit,
    onOpenItem: (id: String) -> Unit,
) {
    val all = state.items
    val selected = remember(all, options) { options.select(all.orEmpty()) }
    // Until the first synchronisation has finished, an empty list does not mean that there is no gear.
    val isLoading = all == null || (all.isEmpty() && !state.sync.hasSynced && state.sync.problem == null)
    PullToRefreshBox(
        isRefreshing = state.sync.isSyncing && !isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        // Everything is in the list, because only something scrollable can be pulled.
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            when {
                isLoading -> item { Loading() }
                all.isEmpty() -> item { Message(stringResource(Res.string.inventory_empty)) }
                else -> item { ListOptions(all, options, onChangeOptions) }
            }
            if (selected.isEmpty() && !all.isNullOrEmpty()) {
                item { Message(stringResource(Res.string.inventory_no_match)) }
            }
            if (options.isGrouped) {
                groups(
                    selected.groupedByModel(),
                    open = options.openGroups,
                    onToggle = { key ->
                        onChangeOptions {
                            it.copy(openGroups = if (key in it.openGroups) it.openGroups - key else it.openGroups + key)
                        }
                    },
                    onOpenItem = onOpenItem,
                )
            } else {
                rows(selected, onOpenItem)
            }
        }
    }
}

private fun LazyListScope.rows(
    items: List<ItemWithStatus>,
    onOpenItem: (id: String) -> Unit,
) = items(items, key = { it.item.id }) { row ->
    ItemRow(row, onClick = { onOpenItem(row.item.id) })
    HorizontalDivider()
}

private fun LazyListScope.groups(
    groups: List<ItemGroup>,
    open: Set<String>,
    onToggle: (key: String) -> Unit,
    onOpenItem: (id: String) -> Unit,
) = groups.forEach { group ->
    // A model that exists only once needs no additional row.
    if (group.items.size == 1) return@forEach rows(group.items, onOpenItem)
    item(key = group.key) {
        GroupRow(group, isOpen = group.key in open, onClick = { onToggle(group.key) })
        HorizontalDivider()
    }
    if (group.key in open) rows(group.items, onOpenItem)
}

@Composable
private fun ListOptions(
    all: List<ItemWithStatus>,
    options: ItemListOptions,
    onChange: ((ItemListOptions) -> ItemListOptions) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        SearchField(options.query, onSearch = { text -> onChange { it.copy(query = text) } })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Only what exists, plus the current choice, so that it can be taken back.
            val categories = remember(all, options) { all.map { it.item.category } + listOfNotNull(options.category) }
            val statuses = remember(all, options) { all.flatMap { it.shownStatuses } + listOfNotNull(options.status) }
            FilterChoice(
                label = stringResource(Res.string.inventory_category),
                value = options.category,
                options = categories.distinct().sorted(),
                optionLabel = { categoryLabel(it) },
                onValueChange = { category -> onChange { it.copy(category = category) } },
            )
            FilterChoice(
                label = stringResource(Res.string.inventory_status),
                value = options.status,
                options = statuses.distinct().sortedBy(urgency::indexOf),
                optionLabel = { statusLabel(it) },
                onValueChange = { status -> onChange { it.copy(status = status) } },
            )
            FilterChip(
                selected = options.isGrouped,
                onClick = { onChange { it.copy(isGrouped = !it.isGrouped) } },
                label = { Text(stringResource(Res.string.inventory_group_by_model)) },
            )
            FilterChip(
                selected = options.sort == ItemSort.NEXT_CHECK,
                onClick = {
                    onChange {
                        it.copy(sort = if (it.sort == ItemSort.TAG) ItemSort.NEXT_CHECK else ItemSort.TAG)
                    }
                },
                label = { Text(stringResource(Res.string.inventory_sort_by_next_check)) },
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onSearch: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onSearch,
        singleLine = true,
        placeholder = { Text(stringResource(Res.string.inventory_search)) },
        leadingIcon = { Icon(painterResource(Res.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onSearch("") }) {
                    Icon(painterResource(Res.drawable.ic_close), stringResource(Res.string.core_clear))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ItemRow(
    row: ItemWithStatus,
    onClick: () -> Unit,
) {
    ListItem(
        overlineContent = {
            Text(row.item.tagId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        },
        supportingContent = {
            val nextCheck = row.nextCheck
            Text(
                when {
                    nextCheck != null -> stringResource(Res.string.inventory_next_check_row, formatDate(nextCheck))
                    row.item.lastInspectionDate == null -> stringResource(Res.string.inventory_not_checked)
                    else -> categoryLabel(row.item.category)
                },
            )
        },
        trailingContent = {
            StatusChips(row.shownStatuses)
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(itemTitle(row.item))
    }
}

@Composable
private fun StatusChips(statuses: Set<DerivedStatus>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
        statuses.forEach { StatusChip(it) }
    }
}

@Composable
private fun GroupRow(
    group: ItemGroup,
    isOpen: Boolean,
    onClick: () -> Unit,
) {
    val tags = remember(group) { group.items.map { it.item.tagId }.sortedWith(TagIds.naturalOrder) }
    ListItem(
        supportingContent = { Text(tags.joinToString(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChips(group.shownStatuses)
                Icon(
                    painterResource(Res.drawable.ic_expand),
                    stringResource(if (isOpen) Res.string.core_collapse else Res.string.core_expand),
                    if (isOpen) Modifier.rotate(HALF_TURN) else Modifier,
                )
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            stringResource(
                Res.string.inventory_group_title,
                group.items.size,
                modelTitle(group.items.first().item),
            ),
        )
    }
}

private const val HALF_TURN = 180f

@Composable
private fun Loading() {
    Column(
        Modifier.fillMaxWidth().padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(stringResource(Res.string.inventory_loading))
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}
