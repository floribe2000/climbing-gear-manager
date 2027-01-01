package com.floribe2000.climbinggear.client.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.inventory.allTagIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * @property isLoading as long as this is true, a missing item does not mean that it does not exist
 * @property kits those that contain the item
 * @property hasDuplicateTag a tag id of the item or of its parts is used more than once in the same inventory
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
    statuses: ItemStatuses,
    engine: SyncEngine,
    private val today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<ItemDetailState> =
        combine(
            statuses.allItemsWithStatus(),
            kits.allKits(),
            engine.canEdit,
            engine.state,
        ) { items, allKits, canEdit, sync ->
            val item = items.find { it.item.id == itemId }
            ItemDetailState(
                isLoading = item == null && sync.isFirstSync,
                item = item,
                kits = allKits.filter { itemId in it.itemIds },
                hasDuplicateTag = item != null && (item.hasTagTwice || items.any { it.hasSameTag(item) }),
                canEdit = canEdit,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemDetailState())

    private fun ItemWithStatus.hasSameTag(other: ItemWithStatus) =
        item.id != other.item.id && item.owner == other.item.owner && item.allTagIds.any { it in other.item.allTagIds }

    private val ItemWithStatus.hasTagTwice get() = item.allTagIds.run { distinct().size < size }

    val latestDate: LocalDate get() = today.value

    fun replacePart(
        partId: String,
        replacement: Replacement,
    ) {
        viewModelScope.launch { repository.update(itemId) { it.withReplacedPart(partId, replacement) } }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(itemId)
            onDeleted()
        }
    }
}
