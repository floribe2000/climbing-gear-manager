package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.app_name
import com.floribe2000.climbinggear.client.resources.core_clear
import com.floribe2000.climbinggear.client.resources.ic_add
import com.floribe2000.climbinggear.client.resources.ic_close
import com.floribe2000.climbinggear.client.resources.ic_search
import com.floribe2000.climbinggear.client.resources.inventory_add
import com.floribe2000.climbinggear.client.resources.inventory_empty
import com.floribe2000.climbinggear.client.resources.inventory_loading
import com.floribe2000.climbinggear.client.resources.inventory_next_check_row
import com.floribe2000.climbinggear.client.resources.inventory_no_match
import com.floribe2000.climbinggear.client.resources.inventory_not_checked
import com.floribe2000.climbinggear.client.resources.inventory_search
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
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
            viewModel.query,
            onSearch = viewModel::search,
            onRefresh = viewModel::refresh,
            onOpenItem = onOpenItem,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemList(
    state: ItemListState,
    query: String,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenItem: (id: String) -> Unit,
) {
    val all = state.items
    val found = remember(all, query) { all.orEmpty().filter { it.item.matches(query) } }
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
                else -> item { SearchField(query, onSearch) }
            }
            if (found.isEmpty() && !all.isNullOrEmpty()) {
                item { Message(stringResource(Res.string.inventory_no_match)) }
            }
            items(found, key = { it.item.id }) { item ->
                ItemRow(item, onClick = { onOpenItem(item.item.id) })
                HorizontalDivider()
            }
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
                StatusChip(row.status)
                // An overdue check, for example, must not hide that the age is unknown as well.
                if (row.isMissingData && row.status != DerivedStatus.MISSING_DATA) {
                    StatusChip(DerivedStatus.MISSING_DATA)
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(itemTitle(row.item))
    }
}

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
