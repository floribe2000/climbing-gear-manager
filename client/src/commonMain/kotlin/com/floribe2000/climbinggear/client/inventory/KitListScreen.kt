package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.clubs.api.InventorySwitcher
import com.floribe2000.climbinggear.client.core.ui.AddButton
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_kit_add
import com.floribe2000.climbinggear.client.resources.inventory_kit_item_count
import com.floribe2000.climbinggear.client.resources.inventory_kits_empty
import com.floribe2000.climbinggear.client.resources.inventory_kits_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** All kits of the chosen inventory. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KitListScreen(
    onOpenKit: (id: String) -> Unit,
    onAddKit: (clubId: String?) -> Unit,
    actions: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<KitListViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val kits = state.kits
    val isLoading = kits == null || (kits.isEmpty() && state.sync.isFirstSync)
    val title = stringResource(Res.string.inventory_kits_title)
    Screen(
        title = title,
        onBack = null,
        titleContent = { InventorySwitcher(title) },
        actions = { actions() },
        floatingActionButton = {
            if (state.canAdd) AddButton(stringResource(Res.string.inventory_kit_add)) { onAddKit(viewModel.clubId) }
        },
    ) {
        PullToRefreshBox(
            isRefreshing = state.sync.isSyncing && !isLoading,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                when {
                    isLoading -> {
                        item { Loading() }
                    }

                    kits.isEmpty() -> {
                        item { Message(stringResource(Res.string.inventory_kits_empty)) }
                    }

                    else -> {
                        items(kits, key = { it.kit.id }) { kit ->
                            KitRow(kit, onClick = { onOpenKit(kit.kit.id) })
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KitRow(
    kit: KitWithItems,
    onClick: () -> Unit,
) {
    ListItem(
        supportingContent = { Text(stringResource(Res.string.inventory_kit_item_count, kit.items.size)) },
        trailingContent = { StatusChips(kit.shownStatuses) },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(kit.kit.name)
    }
}
