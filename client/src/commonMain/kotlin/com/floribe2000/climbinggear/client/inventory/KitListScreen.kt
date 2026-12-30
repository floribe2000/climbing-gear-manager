package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.clubs.api.InventorySwitcher
import com.floribe2000.climbinggear.client.core.ui.AddButton
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.RefreshableList
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.markSelected
import com.floribe2000.climbinggear.client.core.ui.rowColors
import com.floribe2000.climbinggear.client.inventory.api.StatusChips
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
    selected: String?,
    onOpenKit: (id: String) -> Unit,
    onAddKit: (clubId: String?) -> Unit,
    actions: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<KitListViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val owner by viewModel.owner.collectAsStateWithLifecycle()
    val kits = state.kits
    val isLoading = kits == null || (kits.isEmpty() && state.sync.isFirstSync)
    val title = stringResource(Res.string.inventory_kits_title)
    Screen(
        title = title,
        onBack = null,
        titleContent = { InventorySwitcher(title) },
        actions = { actions() },
        floatingActionButton = {
            if (state.canAdd) AddButton(stringResource(Res.string.inventory_kit_add)) { onAddKit(owner.clubId) }
        },
    ) {
        RefreshableList(isLoading, state.sync.isSyncing, viewModel::refresh, key(owner) { rememberLazyListState() }) {
            when {
                isLoading -> {
                    item { Loading() }
                }

                kits.isEmpty() -> {
                    item { Message(stringResource(Res.string.inventory_kits_empty)) }
                }

                else -> {
                    items(kits, key = { it.kit.id }) { kit ->
                        KitRow(kit, isSelected = kit.kit.id == selected, onClick = { onOpenKit(kit.kit.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun KitRow(
    kit: KitWithItems,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        supportingContent = { Text(stringResource(Res.string.inventory_kit_item_count, kit.items.size)) },
        trailingContent = { StatusChips(kit.shownStatuses) },
        modifier = Modifier.clickable(onClick = onClick).markSelected(isSelected),
        colors = rowColors(isSelected),
    ) {
        Text(kit.kit.name)
    }
}
