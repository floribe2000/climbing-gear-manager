package com.floribe2000.climbinggear.client.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** @property items null while loading */
internal data class DashboardState(
    val items: List<ItemWithStatus>? = null,
    val canAdd: Boolean = false,
    val sync: SyncState = SyncState(),
) {
    /** Until the first synchronisation has finished, an empty list does not mean that there is no gear. */
    val isLoading: Boolean get() = items == null || (items.isEmpty() && sync.isFirstSync)
    val sections: List<DueSection> = items.orEmpty().dueSections()
    val nextCheck: ItemWithStatus? get() =
        items
            .orEmpty()
            .filter {
                it.nextCheck != null
            }.minByOrNull { it.nextCheck!! }
}

internal class DashboardViewModel(
    statuses: ItemStatuses,
    private val engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<DashboardState> =
        combine(statuses.itemsWithStatus(), engine.canEdit, engine.state, ::DashboardState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, DashboardState())

    fun refresh() = engine.requestSync()
}
