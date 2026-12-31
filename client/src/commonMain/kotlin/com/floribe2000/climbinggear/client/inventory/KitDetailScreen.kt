package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.inventory.api.ItemRow
import com.floribe2000.climbinggear.client.inventory.api.StatusChips
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_delete
import com.floribe2000.climbinggear.client.resources.ic_delete
import com.floribe2000.climbinggear.client.resources.ic_edit
import com.floribe2000.climbinggear.client.resources.inventory_edit
import com.floribe2000.climbinggear.client.resources.inventory_kit_delete_explanation
import com.floribe2000.climbinggear.client.resources.inventory_kit_delete_title
import com.floribe2000.climbinggear.client.resources.inventory_kit_item_count
import com.floribe2000.climbinggear.client.resources.inventory_kit_not_found
import com.floribe2000.climbinggear.client.resources.inventory_kit_without_items
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The items of one kit and what needs attention.
 *
 * @param onBack null if the kit is shown next to the list
 */
@Composable
internal fun KitDetailScreen(
    kitId: String,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
    onEdit: () -> Unit,
    onOpenItem: (id: String) -> Unit,
) {
    val viewModel = koinViewModel<KitDetailViewModel> { parametersOf(kitId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var deleting by rememberSaveable { mutableStateOf(false) }
    val kit = state.kit
    Screen(
        title = kit?.kit?.name.orEmpty(),
        onBack = onBack,
        actions = {
            if (kit != null) {
                IconButton(onClick = onEdit, enabled = state.canEdit) {
                    Icon(painterResource(Res.drawable.ic_edit), stringResource(Res.string.inventory_edit))
                }
                IconButton(onClick = { deleting = true }, enabled = state.canEdit) {
                    Icon(painterResource(Res.drawable.ic_delete), stringResource(Res.string.inventory_kit_delete_title))
                }
            }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            when {
                kit != null -> {
                    item { KitSummary(kit) }
                    items(kit.items, key = { it.item.id }) { row ->
                        ItemRow(row, Modifier.clickable { onOpenItem(row.item.id) })
                        HorizontalDivider()
                    }
                }

                state.isLoading -> {
                    item { Loading() }
                }

                else -> {
                    item { Message(stringResource(Res.string.inventory_kit_not_found)) }
                }
            }
        }
    }
    // Deleted on another device. Next to the list there is no way back.
    if (onBack == null && kit == null && !state.isLoading) LaunchedEffect(Unit) { onDeleted() }
    if (deleting && kit != null) {
        ConfirmDialog(
            title = stringResource(Res.string.inventory_kit_delete_title),
            text = stringResource(Res.string.inventory_kit_delete_explanation, kit.kit.name),
            confirmLabel = stringResource(Res.string.core_delete),
            onConfirm = { viewModel.delete(onDeleted) },
            onDismiss = { deleting = false },
            canConfirm = state.canEdit,
        )
    }
}

@Composable
private fun KitSummary(kit: KitWithItems) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OwnerNote(kit.kit.owner)
        kit.kit.description?.let { Text(it) }
        if (kit.items.isEmpty()) {
            Text(stringResource(Res.string.inventory_kit_without_items))
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.inventory_kit_item_count, kit.items.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                StatusChips(kit.shownStatuses)
            }
        }
    }
}
