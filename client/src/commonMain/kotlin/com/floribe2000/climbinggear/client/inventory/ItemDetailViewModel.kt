package com.floribe2000.climbinggear.client.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * @property isLoading as long as this is true, a missing item does not mean that it does not exist
 * @property kits those that contain the item
 * @property hasDuplicateTag another item of the same owner carries the same tag id
 */
data class ItemDetailState(
    val isLoading: Boolean = true,
    val item: ItemWithStatus? = null,
    val kits: List<Kit> = emptyList(),
    val hasDuplicateTag: Boolean = false,
    val canEdit: Boolean = false,
)

class ItemDetailViewModel(
    private val itemId: String,
    private val repository: InventoryRepository,
    kits: KitRepository,
    materials: MaterialQueries,
    engine: SyncEngine,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<ItemDetailState> =
        combine(
            itemsWithStatus(repository.allItems(), materials, today),
            kits.allKits(),
            engine.canEdit,
            engine.state,
        ) { items, allKits, canEdit, sync ->
            val item = items.find { it.item.id == itemId }
            ItemDetailState(
                isLoading = item == null && sync.isFirstSync,
                item = item,
                kits = allKits.filter { itemId in it.itemIds },
                hasDuplicateTag = item != null && items.any { it.hasSameTag(item) },
                canEdit = canEdit,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemDetailState())

    private fun ItemWithStatus.hasSameTag(other: ItemWithStatus) =
        item.id != other.item.id && item.owner == other.item.owner && item.tagId == other.item.tagId

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(itemId)
            onDeleted()
        }
    }
}
