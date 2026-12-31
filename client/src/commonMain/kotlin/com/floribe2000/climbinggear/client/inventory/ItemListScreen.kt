package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.clubs.api.InventorySwitcher
import com.floribe2000.climbinggear.client.core.ui.AddButton
import com.floribe2000.climbinggear.client.core.ui.FilterChoice
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.RefreshableList
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.inventory.api.ItemRow
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.SearchField
import com.floribe2000.climbinggear.client.inventory.api.StatusChips
import com.floribe2000.climbinggear.client.inventory.api.categoryLabel
import com.floribe2000.climbinggear.client.inventory.api.modelTitle
import com.floribe2000.climbinggear.client.inventory.api.statusLabel
import com.floribe2000.climbinggear.client.inventory.api.statusesByUrgency
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_collapse
import com.floribe2000.climbinggear.client.resources.core_expand
import com.floribe2000.climbinggear.client.resources.ic_expand
import com.floribe2000.climbinggear.client.resources.inventory_add
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_empty
import com.floribe2000.climbinggear.client.resources.inventory_group_by_model
import com.floribe2000.climbinggear.client.resources.inventory_group_title
import com.floribe2000.climbinggear.client.resources.inventory_items_title
import com.floribe2000.climbinggear.client.resources.inventory_kit
import com.floribe2000.climbinggear.client.resources.inventory_no_match
import com.floribe2000.climbinggear.client.resources.inventory_sort_by_next_check
import com.floribe2000.climbinggear.client.resources.inventory_status
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.inventory.TagIds
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** All items of the chosen inventory. */
@Composable
internal fun ItemListScreen(
    selected: String?,
    onOpenItem: (id: String) -> Unit,
    onAddItem: (clubId: String?) -> Unit,
    actions: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<ItemListViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val owner by viewModel.owner.collectAsStateWithLifecycle()
    val title = stringResource(Res.string.inventory_items_title)
    Screen(
        title = title,
        onBack = null,
        titleContent = { InventorySwitcher(title) },
        actions = { actions() },
        floatingActionButton = {
            if (state.canAdd) {
                AddButton(stringResource(Res.string.inventory_add)) { onAddItem(owner.clubId) }
            }
        },
    ) {
        // The list of another inventory starts at the top.
        key(owner) {
            ItemList(
                state,
                viewModel.options,
                selected,
                onChangeOptions = viewModel::change,
                onRefresh = viewModel::refresh,
                onOpenItem = onOpenItem,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemList(
    state: ItemListState,
    options: ItemListOptions,
    selectedId: String?,
    onChangeOptions: ((ItemListOptions) -> ItemListOptions) -> Unit,
    onRefresh: () -> Unit,
    onOpenItem: (id: String) -> Unit,
) {
    val all = state.items
    val selected = remember(all, state.kits, options) { options.select(all.orEmpty(), state.kits) }
    // Until the first synchronisation has finished, an empty list does not mean that there is no gear.
    val isLoading = all == null || (all.isEmpty() && state.sync.isFirstSync)
    RefreshableList(isLoading, state.sync.isSyncing, onRefresh) {
        when {
            isLoading -> item { Loading() }
            all.isEmpty() -> item { Message(stringResource(Res.string.inventory_empty)) }
            else -> item { ListOptions(all, state.kits, options, onChangeOptions) }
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
                selectedId,
                onOpenItem,
            )
        } else {
            rows(selected, selectedId, onOpenItem)
        }
    }
}

private fun LazyListScope.rows(
    items: List<ItemWithStatus>,
    selectedId: String?,
    onOpenItem: (id: String) -> Unit,
) = items(items, key = { it.item.id }) { row ->
    ItemRow(row, Modifier.clickable { onOpenItem(row.item.id) }, isSelected = row.item.id == selectedId)
    HorizontalDivider()
}

private fun LazyListScope.groups(
    groups: List<ItemGroup>,
    open: Set<String>,
    onToggle: (key: String) -> Unit,
    selectedId: String?,
    onOpenItem: (id: String) -> Unit,
) = groups.forEach { group ->
    // A model that exists only once needs no additional row.
    if (group.items.size == 1) return@forEach rows(group.items, selectedId, onOpenItem)
    item(key = group.key) {
        GroupRow(group, isOpen = group.key in open, onClick = { onToggle(group.key) })
        HorizontalDivider()
    }
    if (group.key in open) rows(group.items, selectedId, onOpenItem)
}

@Composable
private fun ListOptions(
    all: List<ItemWithStatus>,
    kits: List<Kit>,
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
                options = statuses.distinct().sortedBy(statusesByUrgency::indexOf),
                optionLabel = { statusLabel(it) },
                onValueChange = { status -> onChange { it.copy(status = status) } },
            )
            if (kits.isNotEmpty()) {
                FilterChoice(
                    label = stringResource(Res.string.inventory_kit),
                    value = kits.find { it.id == options.kitId },
                    options = kits,
                    optionLabel = { it.name },
                    onValueChange = { kit -> onChange { it.copy(kitId = kit?.id) } },
                )
            }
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
